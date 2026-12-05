package com.newrelic.collector;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Owns the connect state machine: connects on a background daemon thread with the standard backoff,
 * reconnects when the collector asks for a restart, stops on a disconnect, and runs harvest tasks.
 * Nothing here blocks the application thread or throws into it.
 */
public class CollectorLifecycle {
    /** Seconds to wait between connect attempts; the last value repeats forever (Connect backoff table). */
    static final int[] BACKOFF_SECONDS = {0, 15, 15, 30, 60, 120, 300};

    public interface StartupOptionsSupplier {
        Map<String, Object> get();
    }

    private final CollectorClient client;
    private final StartupOptionsSupplier startupOptions;
    private final ConnectionListener listener;
    private final Logger logger;
    private final ScheduledExecutorService executor;
    private final AtomicBoolean stopped = new AtomicBoolean();
    private final AtomicBoolean connectScheduled = new AtomicBoolean();
    private final AtomicInteger failedAttempts = new AtomicInteger();
    private final java.util.concurrent.atomic.AtomicReference<CountDownLatch> connectedLatch =
            new java.util.concurrent.atomic.AtomicReference<>(new CountDownLatch(1));
    private final int[] backoffSeconds;

    public CollectorLifecycle(CollectorClient client, StartupOptionsSupplier startupOptions, ConnectionListener listener, Logger logger) {
        this(client, startupOptions, listener, logger, BACKOFF_SECONDS);
    }

    CollectorLifecycle(CollectorClient client, StartupOptionsSupplier startupOptions, ConnectionListener listener, Logger logger, int[] backoffSeconds) {
        this.client = client;
        this.startupOptions = startupOptions;
        this.listener = listener;
        this.logger = logger;
        this.backoffSeconds = backoffSeconds;
        this.executor = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "New Relic OTel Distro Collector");
                thread.setDaemon(true);
                return thread;
            }
        });
    }

    /** Begins connecting in the background and returns immediately. */
    public void start() {
        scheduleConnect(0);
    }

    public boolean isConnected() {
        return client.getConnectResponse() != null;
    }

    /** Waits for the first (or next) successful connect. Meant for tests and shutdown ordering, not the app thread. */
    public boolean awaitConnected(long timeout, TimeUnit unit) throws InterruptedException {
        return connectedLatch.get().await(timeout, unit);
    }

    public ConnectResponse getConnectResponse() {
        return client.getConnectResponse();
    }

    /** Runs a harvest task on the lifecycle thread; the task's failures are logged, never propagated. */
    public ScheduledFuture<?> scheduleHarvest(final String name, final Runnable task, long initialDelayMillis, long periodMillis) {
        return executor.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                try {
                    task.run();
                } catch (Throwable t) {
                    logger.log(Level.WARNING, "The " + name + " harvest failed and will be retried next cycle: " + t, t);
                }
            }
        }, initialDelayMillis, periodMillis, TimeUnit.MILLISECONDS);
    }

    /** Sends a payload and translates the outcome into what the caller should do with its data. */
    public SendResult send(String method, Object payload) {
        if (stopped.get() || !isConnected()) {
            return SendResult.NOT_CONNECTED;
        }
        try {
            client.send(method, payload);
            logger.log(Level.FINE, "The collector accepted {0}.", method);
            return SendResult.SENT;
        } catch (CollectorException.ForceRestartException | CollectorException.LicenseException e) {
            logger.log(Level.INFO, "{0} Reconnecting.", e.getMessage());
            reconnect();
            return SendResult.RETRY_LATER;
        } catch (CollectorException.ForceDisconnectException e) {
            logger.log(Level.SEVERE, "{0} The New Relic OTel distro will stop reporting data.", e.getMessage());
            stopReporting();
            return SendResult.DISCARD;
        } catch (CollectorException.PayloadTooLargeException e) {
            logger.log(Level.WARNING, e.getMessage());
            return SendResult.DISCARD;
        } catch (CollectorException.HttpException e) {
            if (e.isRetryable()) {
                logger.log(Level.INFO, "{0} The data will be retried on the next harvest.", e.getMessage());
                return SendResult.RETRY_LATER;
            }
            logger.log(Level.WARNING, "{0} The data was discarded.", e.getMessage());
            return SendResult.DISCARD;
        } catch (CollectorException e) {
            logger.log(Level.WARNING, "{0} The data was discarded.", e.getMessage());
            return SendResult.DISCARD;
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "Unexpected failure sending " + method + ": " + e + ". The data will be retried on the next harvest.", e);
            return SendResult.RETRY_LATER;
        }
    }

    /** Ends the session with the collector (best effort) and stops background work. */
    public void shutdown() {
        if (stopped.compareAndSet(false, true)) {
            client.shutdown();
            client.close();
            executor.shutdownNow();
        }
    }

    private void reconnect() {
        client.clearConnection();
        connectedLatch.set(new CountDownLatch(1));
        failedAttempts.set(0);
        scheduleConnect(0);
    }

    private void stopReporting() {
        client.clearConnection();
        stopped.set(true);
        listener.disconnected();
        executor.shutdownNow();
        client.close();
    }

    private void scheduleConnect(long delaySeconds) {
        if (stopped.get() || !connectScheduled.compareAndSet(false, true)) {
            return;
        }
        try {
            executor.schedule(new Runnable() {
                @Override
                public void run() {
                    connectScheduled.set(false);
                    attemptConnect();
                }
            }, delaySeconds, TimeUnit.SECONDS);
        } catch (RuntimeException e) {
            connectScheduled.set(false);
            logger.log(Level.FINE, "Connect was not scheduled because the lifecycle is shut down: {0}", e.toString());
        }
    }

    private void attemptConnect() {
        if (stopped.get()) {
            return;
        }
        try {
            client.preconnect();
            ConnectResponse response = client.connect(startupOptions.get());
            failedAttempts.set(0);
            logger.log(Level.INFO, "Connected to the New Relic collector. Run id {0}, entity guid {1}.",
                    new Object[] {response.getRunId(), response.getEntityGuid()});
            connectedLatch.get().countDown();
            listener.connected(response);
        } catch (CollectorException.ForceDisconnectException e) {
            logger.log(Level.SEVERE, "{0} The New Relic OTel distro will stop reporting data.", e.getMessage());
            stopReporting();
        } catch (CollectorException | RuntimeException e) {
            int attempt = failedAttempts.getAndIncrement();
            int delay = backoffSeconds[Math.min(attempt, backoffSeconds.length - 1)];
            logger.log(Level.WARNING, "Could not connect to the New Relic collector: {0}. Retrying in {1} seconds.", new Object[] {e.getMessage(), delay});
            scheduleConnect(delay);
        }
    }
}
