/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.NoOpPrivateApi;
import com.newrelic.agent.bridge.PrivateApi;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.Closeable;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * An application handshake can arrive before the agent's sampler service exists. The flush must be scheduled by a later
 * handshake instead of never again, and the buffered events must stay bounded meanwhile.
 */
@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "leave-me-alone" })
public class TlsFlushRetryTest {

    private static TestCertificates.Issued rsaRoot;
    private static TestCertificates.Issued rsaLeaf;
    private static TlsTestSupport.Server rsaServer;

    private PrivateApi previousApi;
    private boolean previouslyScheduled;

    @BeforeClass
    public static void startServer() throws Exception {
        rsaRoot = TestCertificates.rsaRoot();
        rsaLeaf = TestCertificates.rsaLeaf(rsaRoot);
        rsaServer = new TlsTestSupport.Server(rsaLeaf, rsaLeaf.certificate, rsaRoot.certificate);
    }

    @AfterClass
    public static void stopServer() throws Exception {
        rsaServer.close();
    }

    @Before
    public void swapApi() {
        TlsTestSupport.reset();
        previousApi = AgentBridge.privateApi;
        previouslyScheduled = TlsEvents.flushScheduled.getAndSet(false);
    }

    @After
    public void restoreApi() {
        AgentBridge.privateApi = previousApi;
        TlsEvents.flushScheduled.set(previouslyScheduled);
        TlsEvents.nextRetryNanos = System.nanoTime();
        TlsTestSupport.reset();
    }

    @Test
    public void aFailedRegistrationIsRetriedByALaterHandshake() throws Exception {
        final AtomicInteger attempts = new AtomicInteger();
        final AtomicReference<Runnable> sampler = new AtomicReference<>();
        AgentBridge.privateApi = new NoOpPrivateApi() {
            @Override
            public Closeable addSampler(Runnable runnable, int period, TimeUnit unit) {
                if (attempts.incrementAndGet() == 1) {
                    throw new NullPointerException("the sampler service does not exist yet");
                }
                sampler.set(runnable);
                return new Closeable() {
                    @Override
                    public void close() throws IOException {
                    }
                };
            }
        };

        handshake("first.example");
        assertEquals(1, attempts.get());
        assertFalse("a failed registration must leave the flag clear", TlsEvents.flushScheduled.get());
        assertNull(sampler.get());

        handshake("second.example");
        assertEquals(2, attempts.get());
        assertTrue(TlsEvents.flushScheduled.get());
        assertNotNull("the retry did not register the flush sampler", sampler.get());

        handshake("third.example");
        assertEquals("a registered sampler must not be registered again", 2, attempts.get());

        TlsEvents.FlushSampler flushSampler = (TlsEvents.FlushSampler) sampler.get();
        try {
            flushSampler.run();
            List<Map<String, Object>> connections = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT);
            assertEquals("events buffered before the retry must flush", 3, connections.size());
        } finally {
            if (flushSampler.hook != null) {
                Runtime.getRuntime().removeShutdownHook(flushSampler.hook);
            }
        }
    }

    @Test
    public void aSamplerServiceThatReturnsNullIsRetried() throws Exception {
        final AtomicInteger attempts = new AtomicInteger();
        AgentBridge.privateApi = new NoOpPrivateApi() {
            @Override
            public Closeable addSampler(Runnable runnable, int period, TimeUnit unit) {
                attempts.incrementAndGet();
                return null;
            }
        };

        handshake("first.example");
        handshake("second.example");

        assertEquals(2, attempts.get());
        assertFalse(TlsEvents.flushScheduled.get());
    }

    @Test
    public void pendingEventsStayBoundedWhileTheFlushCannotBeScheduled() throws Exception {
        AgentBridge.privateApi = new NoOpPrivateApi() {
            @Override
            public Closeable addSampler(Runnable runnable, int period, TimeUnit unit) {
                throw new IllegalStateException("no sampler service");
            }
        };

        // Each fresh window accepts up to 100 more events per type, as the next hours would.
        int handshakes = 3 * TlsEvents.MAX_PENDING_EVENTS;
        for (int i = 0; i < handshakes; i++) {
            TlsEvents.window.set(new TlsEvents.Window(System.currentTimeMillis()));
            handshake("peer" + i + ".example");
        }

        assertEquals(TlsEvents.MAX_PENDING_EVENTS, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
        assertEquals(TlsEvents.MAX_PENDING_EVENTS, TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).size());
    }

    @Test
    public void dedupHitsRetryAFlushThatCouldNotBeScheduled() throws Exception {
        final AtomicInteger attempts = new AtomicInteger();
        final AtomicReference<Runnable> sampler = new AtomicReference<>();
        AgentBridge.privateApi = new NoOpPrivateApi() {
            @Override
            public Closeable addSampler(Runnable runnable, int period, TimeUnit unit) {
                if (attempts.incrementAndGet() <= 3) {
                    throw new IllegalStateException("the sampler service does not exist yet");
                }
                sampler.set(runnable);
                return new Closeable() {
                    @Override
                    public void close() throws IOException {
                    }
                };
            }
        };

        handshake("only.example");
        assertEquals(1, attempts.get());

        // Handshakes within the retry interval do not each attempt registration.
        handshake("only.example");
        handshake("only.example");
        assertEquals(1, attempts.get());

        for (int hit = 0; hit < 5 && sampler.get() == null; hit++) {
            TlsEvents.nextRetryNanos = System.nanoTime();
            handshake("only.example");
        }
        assertEquals(4, attempts.get());
        assertNotNull("dedup hits never registered the flush sampler", sampler.get());

        TlsEvents.FlushSampler flushSampler = (TlsEvents.FlushSampler) sampler.get();
        try {
            flushSampler.run();
            assertEquals(1, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
            assertEquals(2, TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).size());
        } finally {
            if (flushSampler.hook != null) {
                Runtime.getRuntime().removeShutdownHook(flushSampler.hook);
            }
        }
    }

    @Test
    public void handshakesAfterTheCapsAreSpentRetryTheFlush() throws Exception {
        final AtomicInteger attempts = new AtomicInteger();
        AgentBridge.privateApi = new NoOpPrivateApi() {
            @Override
            public Closeable addSampler(Runnable runnable, int period, TimeUnit unit) {
                attempts.incrementAndGet();
                throw new IllegalStateException("no sampler service");
            }
        };

        handshake("first.example");
        assertEquals(1, attempts.get());

        TlsEvents.Window spent = new TlsEvents.Window(System.currentTimeMillis());
        spent.connectionEvents.set(TlsEvents.MAX_NEW_EVENTS_PER_HOUR);
        spent.certificateEvents.set(TlsEvents.MAX_NEW_EVENTS_PER_HOUR);
        TlsEvents.window.set(spent);
        TlsEvents.nextRetryNanos = System.nanoTime();
        handshake("second.example");

        assertEquals(2, attempts.get());
    }

    @Test
    public void aFlushThatIsAlreadyScheduledIsNotRetried() throws Exception {
        final AtomicInteger attempts = new AtomicInteger();
        AgentBridge.privateApi = new NoOpPrivateApi() {
            @Override
            public Closeable addSampler(Runnable runnable, int period, TimeUnit unit) {
                attempts.incrementAndGet();
                return new Closeable() {
                    @Override
                    public void close() throws IOException {
                    }
                };
            }
        };

        handshake("only.example");
        TlsEvents.nextRetryNanos = System.nanoTime();
        handshake("only.example");

        assertEquals(1, attempts.get());
    }

    private static void handshake(String serverName) throws Exception {
        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", new TlsTestSupport.ChainTrustManager(rsaRoot.certificate), serverName);
    }
}
