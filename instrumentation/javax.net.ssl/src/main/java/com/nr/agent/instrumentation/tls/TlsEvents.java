/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.api.agent.Config;
import com.newrelic.api.agent.Insights;
import com.newrelic.api.agent.weaver.internal.WeavePackageType;

import javax.net.ssl.ExtendedSSLSession;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SNIServerName;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

/**
 * Records {@code SSLConnectionDetails} and {@code SSLPeerCertificate} custom events for server certificate chains that
 * pass trust validation. Each distinct connection is recorded at most once per hour, and each event type is capped per
 * hour because these events count against the application's custom event limits. Buffered events are handed to the
 * custom event API every few seconds, off the handshake path. Connections made by the agent itself are not recorded.
 * <p>
 * Public because it is called from woven JDK classes in other packages.
 */
public final class TlsEvents {

    static final String CONNECTION_EVENT = "SSLConnectionDetails";
    static final String CERTIFICATE_EVENT = "SSLPeerCertificate";
    static final int MAX_NEW_EVENTS_PER_HOUR = 100;
    static final int MAX_TRACKED_CONNECTIONS = 1000;
    static final long DEDUP_WINDOW_MILLIS = TimeUnit.HOURS.toMillis(1);
    static final int FLUSH_SECONDS = 5;
    // The agent's shaded dependencies, and the security agent's own classes and relocated dependencies (its WebSocket client).
    private static final String[] AGENT_PACKAGES = { "com.newrelic.agent.deps.", "com.newrelic.agent.security." };

    static final AtomicReference<Window> window = new AtomicReference<>(new Window(System.currentTimeMillis()));
    // Bounded, so that events buffered while the flush cannot be scheduled do not pile up across windows.
    static final int MAX_PENDING_EVENTS = 2 * MAX_NEW_EVENTS_PER_HOUR;
    private static final Queue<Map<String, Object>> pendingConnections = new LinkedBlockingQueue<>(MAX_PENDING_EVENTS);
    private static final Queue<Map<String, Object>> pendingCertificates = new LinkedBlockingQueue<>(MAX_PENDING_EVENTS);
    static final AtomicBoolean flushScheduled = new AtomicBoolean();
    static volatile long nextRetryNanos = System.nanoTime();
    static final AtomicBoolean errorLogged = new AtomicBoolean();
    private static final AtomicBoolean scheduleErrorLogged = new AtomicBoolean();
    private static final ThreadLocal<int[]> trustCheckDepth = new ThreadLocal<>();

    private TlsEvents() {
    }

    /**
     * The connections and events accepted during one dedup window. A new window replaces the old one in a single step.
     */
    static final class Window {
        final long startMillis;
        final Set<String> appConnections = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
        final AtomicInteger connectionEvents = new AtomicInteger();
        final AtomicInteger certificateEvents = new AtomicInteger();

        Window(long startMillis) {
            this.startMillis = startMillis;
        }

        boolean isFull() {
            return connectionEvents.get() >= MAX_NEW_EVENTS_PER_HOUR && certificateEvents.get() >= MAX_NEW_EVENTS_PER_HOUR;
        }

        static boolean tryAccept(AtomicInteger counter) {
            if (counter.incrementAndGet() > MAX_NEW_EVENTS_PER_HOUR) {
                counter.decrementAndGet();
                return false;
            }
            return true;
        }
    }

    /**
     * Marks the start of a woven {@code checkServerTrusted} on this thread. Returns whether it is the outermost one. A
     * trust manager that wraps another woven one would otherwise record at the inner call, before its own verdict.
     */
    public static boolean enterTrustCheck() {
        int[] depth = trustCheckDepth.get();
        if (depth == null) {
            depth = new int[1];
            trustCheckDepth.set(depth);
        }
        return depth[0]++ == 0;
    }

    public static void exitTrustCheck() {
        int[] depth = trustCheckDepth.get();
        if (depth != null && --depth[0] <= 0) {
            trustCheckDepth.remove();
        }
    }

    public static void recordTrustedServer(Socket socket, X509Certificate[] chain) {
        try {
            retryFlushIfPending();
            Window current = currentWindow();
            if (!hasLeaf(chain) || !recordingAllowed(current)) {
                return;
            }
            SSLSession session = socket instanceof SSLSocket ? ((SSLSocket) socket).getHandshakeSession() : null;
            String host = requestedServerName(session);
            if (host == null && session != null) {
                host = session.getPeerHost();
            }
            int port = session == null ? -1 : session.getPeerPort();
            if (host == null && socket != null) {
                SocketAddress address = socket.getRemoteSocketAddress();
                host = address instanceof InetSocketAddress ? ((InetSocketAddress) address).getHostString() : null;
            }
            if (port <= 0 && socket != null) {
                port = socket.getPort();
            }
            record(current, host, port, session, chain, socket, null);
        } catch (Throwable t) {
            logOnce(t);
        }
    }

    public static void recordTrustedServer(SSLEngine engine, X509Certificate[] chain) {
        try {
            retryFlushIfPending();
            Window current = currentWindow();
            if (!hasLeaf(chain) || !recordingAllowed(current)) {
                return;
            }
            if (engine == null) {
                record(current, null, -1, null, chain, null, null);
            } else {
                SSLSession session = engine.getHandshakeSession();
                String host = requestedServerName(session);
                String peerHost = host == null ? engine.getPeerHost() : host;
                record(current, peerHost, engine.getPeerPort(), session, chain, null, engine);
            }
        } catch (Throwable t) {
            logOnce(t);
        }
    }

    /**
     * Hands the buffered events to the custom event API.
     */
    public static void flush() {
        try {
            List<Map<String, Object>> connectionEvents = drain(pendingConnections);
            List<Map<String, Object>> certificateEvents = drain(pendingCertificates);
            if (connectionEvents.isEmpty() && certificateEvents.isEmpty()) {
                return;
            }

            Map<String, String> linkingMetadata = AgentBridge.getAgent().getLinkingMetadata();
            String entityGuid = linkingMetadata == null ? null : emptyToNull(linkingMetadata.get("entity.guid"));
            String hostname = linkingMetadata == null ? null : emptyToNull(linkingMetadata.get("hostname"));
            long now = System.currentTimeMillis();
            Insights insights = AgentBridge.getAgent().getInsights();

            // An internal source keeps these calls from recording Supportability/API/RecordCustomEvent/API for the customer.
            WeavePackageType previousSource = AgentBridge.currentApiSource.get();
            AgentBridge.currentApiSource.set(WeavePackageType.INTERNAL);
            try {
                for (Map<String, Object> event : connectionEvents) {
                    CertificateAttributes.putIfPresent(event, "entityGuid", entityGuid);
                    CertificateAttributes.putIfPresent(event, "host", hostname);
                    insights.recordCustomEvent(CONNECTION_EVENT, event);
                }
                for (Map<String, Object> event : certificateEvents) {
                    CertificateAttributes.putIfPresent(event, "entityGuid", entityGuid);
                    Object expires = event.get("expiresEpochMillis");
                    if (expires instanceof Long) {
                        event.put("expirationInMillis", (Long) expires - now);
                    }
                    insights.recordCustomEvent(CERTIFICATE_EVENT, event);
                }
            } finally {
                AgentBridge.currentApiSource.set(previousSource);
            }
        } catch (Throwable t) {
            logOnce(t);
        }
    }

    private static void record(Window current, String host, int port, SSLSession session, X509Certificate[] chain,
                               Socket socket, SSLEngine engine) throws Exception {
        String protocol = session == null ? null : session.getProtocol();
        String cipherSuite = session == null ? null : session.getCipherSuite();
        String key = host + '|' + port + '|' + protocol + '|' + cipherSuite + '|' + sha256(chain[0].getEncoded());
        if (current.appConnections.contains(key) || isAgentConnection()) {
            return;
        }
        if (current.appConnections.size() >= MAX_TRACKED_CONNECTIONS || !current.appConnections.add(key)) {
            return;
        }

        Integer peerPort = port > 0 ? port : null;
        Map<String, Object> connection = new HashMap<>();
        CertificateAttributes.putIfPresent(connection, "peerHostName", host);
        CertificateAttributes.putIfPresent(connection, "peerPort", peerPort);
        CertificateAttributes.putIfPresent(connection, "protocolVersion", protocol);
        CertificateAttributes.putIfPresent(connection, "cipherSuite", cipherSuite);
        CertificateAttributes.putIfPresent(connection, "principalName", CertificateAttributes.name(chain[0].getSubjectX500Principal()));
        try {
            OfferedGroups.putAttributes(connection, parametersOf(socket, engine), socket != null ? socket : engine);
        } catch (Throwable t) {
            logOnce(t);
        }
        connection.put("language", "java");
        if (Window.tryAccept(current.connectionEvents)) {
            pendingConnections.offer(connection);
        }

        for (int sequence = 0; sequence < chain.length; sequence++) {
            if (chain[sequence] != null && Window.tryAccept(current.certificateEvents)) {
                pendingCertificates.offer(certificateEvent(host, peerPort, sequence, chain[sequence]));
            }
        }
        scheduleFlush();
    }

    private static SSLParameters parametersOf(Socket socket, SSLEngine engine) {
        if (socket instanceof SSLSocket) {
            return ((SSLSocket) socket).getSSLParameters();
        }
        return engine == null ? null : engine.getSSLParameters();
    }

    private static Map<String, Object> certificateEvent(String host, Integer peerPort, int sequence, X509Certificate certificate) {
        PublicKey key = certificate.getPublicKey();
        Map<String, Object> event = new HashMap<>();
        CertificateAttributes.putIfPresent(event, "peerHostName", host);
        CertificateAttributes.putIfPresent(event, "peerPort", peerPort);
        event.put("sequence", sequence);
        CertificateAttributes.putIfPresent(event, "principalName", CertificateAttributes.name(certificate.getSubjectX500Principal()));
        CertificateAttributes.putIfPresent(event, "issuerName", CertificateAttributes.name(certificate.getIssuerX500Principal()));
        CertificateAttributes.putIfPresent(event, "serialNumber", CertificateAttributes.serialNumber(certificate));
        event.put("expiresEpochMillis", certificate.getNotAfter().getTime());
        CertificateAttributes.putIfPresent(event, "keyAlgorithm", CertificateAttributes.keyAlgorithm(key));
        CertificateAttributes.putIfPresent(event, "keySize", CertificateAttributes.keySize(key));
        CertificateAttributes.putIfPresent(event, "signatureAlgorithm", CertificateAttributes.signatureAlgorithm(certificate));
        event.put("language", "java");
        return event;
    }

    static Window currentWindow() {
        Window current = window.get();
        long now = System.currentTimeMillis();
        if (now - current.startMillis < DEDUP_WINDOW_MILLIS) {
            return current;
        }
        Window fresh = new Window(now);
        return window.compareAndSet(current, fresh) ? fresh : window.get();
    }

    // The agent's collector, preconnect redirect and trace observer connections all run through its shaded HTTP and gRPC
    // clients, and the security agent's validator connection through its own WebSocket client. Their keys are never added to the dedup set, so the same server reached by the application is still
    // recorded. The stack is walked for each handshake that is not already deduplicated.
    private static boolean isAgentConnection() {
        for (StackTraceElement frame : new Throwable().getStackTrace()) {
            String className = frame.getClassName();
            for (String agentPackage : AGENT_PACKAGES) {
                if (className.startsWith(agentPackage)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasLeaf(X509Certificate[] chain) {
        return chain != null && chain.length > 0 && chain[0] != null;
    }

    private static String requestedServerName(SSLSession session) {
        if (!(session instanceof ExtendedSSLSession)) {
            return null;
        }
        try {
            for (SNIServerName name : ((ExtendedSSLSession) session).getRequestedServerNames()) {
                if (name instanceof SNIHostName) {
                    return ((SNIHostName) name).getAsciiName();
                }
            }
        } catch (UnsupportedOperationException ignored) {
            // Some providers do not report requested server names; the peer host is used instead.
        }
        return null;
    }

    private static String sha256(byte[] encoded) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(encoded);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            hex.append(Character.forDigit((b >> 4) & 0xf, 16)).append(Character.forDigit(b & 0xf, 16));
        }
        return hex.toString();
    }

    private static List<Map<String, Object>> drain(Queue<Map<String, Object>> queue) {
        List<Map<String, Object>> drained = new ArrayList<>();
        Map<String, Object> event;
        while ((event = queue.poll()) != null) {
            drained.add(event);
        }
        return drained;
    }

    private static boolean recordingAllowed(Window current) {
        if (current.isFull()) {
            return false;
        }
        Config config = AgentBridge.getAgent().getConfig();
        return !isTrue(config.getValue("high_security"), false)
                && isTrue(config.getValue("custom_insights_events.enabled"), true);
    }

    private static boolean isTrue(Object value, boolean defaultValue) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof String) {
            return Boolean.parseBoolean((String) value);
        }
        return defaultValue;
    }

    // The sampler runs on the agent's own sampler thread. Registering the hook there, instead of on the application
    // thread that recorded the first event, keeps the hook thread from inheriting that thread's context class loader,
    // access control context and inheritable thread locals, any of which would keep a web application's class loader
    // reachable until the JVM exits. The first run is FLUSH_SECONDS after the first event, so a JVM that exits sooner
    // does not flush the events it buffered.
    //
    // The sampler service may not exist yet when an application handshake arrives during agent startup, or may be shut
    // down. The flag is cleared when registration fails, so a later event retries. Retries happen only for handshakes
    // that record a new event, which the per-window caps bound, and the pending queues are bounded meanwhile.
    static void scheduleFlush() {
        if (!flushScheduled.compareAndSet(false, true)) {
            return;
        }
        boolean registered = false;
        try {
            registered = AgentBridge.privateApi.addSampler(new FlushSampler(), FLUSH_SECONDS, TimeUnit.SECONDS) != null;
            if (!registered) {
                logScheduleFailureOnce(new IllegalStateException("The sampler service did not accept the TLS flush sampler"));
            }
        } catch (Throwable t) {
            logScheduleFailureOnce(t);
        } finally {
            if (!registered) {
                nextRetryNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(FLUSH_SECONDS);
                flushScheduled.set(false);
            }
        }
    }

    // A handshake that is a dedup hit, or that arrives after the caps are spent, records nothing and so never reaches
    // scheduleFlush. Without this, events whose first scheduling attempt failed would wait for a new peer. Handshakes
    // are frequent and addSampler can keep failing, for example once the sampler service is shut down, so attempts are
    // spaced out. The common case is one volatile read.
    private static void retryFlushIfPending() {
        if (flushScheduled.get() || (pendingConnections.isEmpty() && pendingCertificates.isEmpty())) {
            return;
        }
        if (System.nanoTime() - nextRetryNanos >= 0) {
            scheduleFlush();
        }
    }

    private static void logScheduleFailureOnce(Throwable t) {
        if (scheduleErrorLogged.compareAndSet(false, true)) {
            AgentBridge.getAgent().getLogger().log(Level.FINE, t, "Unable to schedule the TLS events flush. It is retried when the next event is recorded, and this is not logged again.");
        }
    }

    static final class FlushSampler implements Runnable {
        private final AtomicBoolean hookRegistered = new AtomicBoolean();
        volatile Thread hook;

        @Override
        public void run() {
            // The sampler service logs anything thrown from here at ERROR on every run.
            try {
                if (hookRegistered.compareAndSet(false, true)) {
                    try {
                        Thread thread = flushThread(this);
                        Runtime.getRuntime().addShutdownHook(thread);
                        hook = thread;
                    } catch (Throwable t) {
                        logOnce(t);
                    }
                }
                flush();
            } catch (Throwable t) {
                logOnce(t);
            }
        }
    }

    // A null context class loader does not stop a thread from holding its creator's class loader, since an unstarted
    // Thread also keeps the creator's access control context. This runs on an agent thread, so there is none to hold.
    static Thread flushThread(Runnable flush) {
        Thread thread = new Thread(flush, "New Relic TLS Events Flush");
        thread.setContextClassLoader(null);
        thread.setDaemon(true);
        return thread;
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private static void logOnce(Throwable t) {
        if (errorLogged.compareAndSet(false, true)) {
            try {
                AgentBridge.getAgent().getLogger().log(Level.FINE, t, "Unable to record TLS connection details. Further errors will not be logged.");
            } catch (Throwable ignored) {
                // A failing logger must not turn a swallowed error into one that reaches the caller.
            }
        }
    }
}
