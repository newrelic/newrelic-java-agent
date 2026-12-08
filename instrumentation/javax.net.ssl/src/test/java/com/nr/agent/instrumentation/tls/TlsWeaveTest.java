/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.X509ExtendedTrustManager;
import java.net.Socket;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Runs the real {@code X509ExtendedTrustManager_Instrumentation} weave over the trust managers below, through
 * {@link WeavedClassLoader}. The trust managers never call {@link TlsEvents}.
 */
@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "leave-me-alone" })
public class TlsWeaveTest {

    private static WeavedClassLoader loader;
    private static TestCertificates.Issued certificate;
    private static TlsTestSupport.Server server;

    @BeforeClass
    public static void startServer() throws Exception {
        loader = new WeavedClassLoader(new HashSet<>(Arrays.asList(TrustingManager.class.getName(), RejectingManager.class.getName(), DelegatingManager.class.getName())));
        certificate = TestCertificates.ecSelfSigned();
        server = new TlsTestSupport.Server(certificate, certificate.certificate);
    }

    @AfterClass
    public static void stopServer() throws Exception {
        if (server != null) {
            server.close();
        }
    }

    @Before
    @After
    public void reset() {
        TlsTestSupport.reset();
    }

    @Test
    public void trustManagerSubclassIsWovenAndRecordsTheHandshake() throws Exception {
        TlsTestSupport.handshake(server.port(), "TLSv1.2", woven(TrustingManager.class));

        List<Map<String, Object>> connections = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT);
        assertEquals(1, connections.size());
        assertEquals("TLSv1.2", connections.get(0).get("protocolVersion"));
        assertEquals(TestCertificates.EC_SUBJECT, connections.get(0).get("principalName"));
        assertEquals(1, TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).size());
    }

    @Test
    public void engineVariantIsWovenToo() throws Exception {
        woven(TrustingManager.class).checkServerTrusted(new X509Certificate[] { certificate.certificate }, "EC",
                TlsTestSupport.engine("engine.example", 8443));

        List<Map<String, Object>> connections = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT);
        assertEquals(1, connections.size());
        assertEquals("engine.example", connections.get(0).get("peerHostName"));
        assertEquals(8443, connections.get(0).get("peerPort"));
    }

    @Test
    public void delegatingWrapperRecordsOnce() throws Exception {
        TlsTestSupport.handshake(server.port(), "TLSv1.2", wrapper(DelegatingManager.PASS_THROUGH));

        assertEquals(1, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
        assertEquals(1, TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).size());
    }

    @Test
    public void wrapperThatPassesNoSocketToItsDelegateRecordsOnce() throws Exception {
        TlsTestSupport.handshake(server.port(), "TLSv1.2", wrapper(DelegatingManager.NO_SOCKET));

        List<Map<String, Object>> connections = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT);
        assertEquals(1, connections.size());
        assertEquals("localhost", connections.get(0).get("peerHostName"));
        assertEquals(1, TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).size());
    }

    @Test
    public void wrapperThatRejectsAfterItsDelegateAcceptsRecordsNothing() throws Exception {
        try {
            TlsTestSupport.handshake(server.port(), "TLSv1.2", wrapper(DelegatingManager.REJECT_AFTER));
            fail("handshake with a rejected certificate should fail");
        } catch (SSLHandshakeException expected) {
        }

        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).isEmpty());
        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).isEmpty());
    }

    @Test
    public void rejectedChainIsNotRecorded() throws Exception {
        try {
            TlsTestSupport.handshake(server.port(), "TLSv1.2", woven(RejectingManager.class));
            fail("handshake with a rejected certificate should fail");
        } catch (SSLHandshakeException expected) {
        }

        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).isEmpty());
        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).isEmpty());
    }

    private static X509ExtendedTrustManager wrapper(String behavior) throws Exception {
        return (X509ExtendedTrustManager) loader.loadClass(DelegatingManager.class.getName())
                .getConstructor(X509ExtendedTrustManager.class, String.class)
                .newInstance(woven(TrustingManager.class), behavior);
    }

    private static X509ExtendedTrustManager woven(Class<?> trustManager) throws Exception {
        return (X509ExtendedTrustManager) loader.loadClass(trustManager.getName()).getDeclaredConstructor().newInstance();
    }

    public static class TrustingManager extends X509ExtendedTrustManager {
        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return new X509Certificate[0];
        }
    }

    public static class RejectingManager extends TrustingManager {
        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
            throw new CertificateException("rejected");
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
            throw new CertificateException("rejected");
        }
    }

    /**
     * Wraps another trust manager the way pinning and logging wrappers do, calling the woven delegate from inside its
     * own woven method.
     */
    public static class DelegatingManager extends TrustingManager {
        static final String PASS_THROUGH = "pass-through";
        static final String NO_SOCKET = "no-socket";
        static final String REJECT_AFTER = "reject-after";

        private final X509ExtendedTrustManager delegate;
        private final String behavior;

        public DelegatingManager(X509ExtendedTrustManager delegate, String behavior) {
            this.delegate = delegate;
            this.behavior = behavior;
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
            delegate.checkServerTrusted(chain, authType, NO_SOCKET.equals(behavior) ? null : socket);
            rejectIfRequested();
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
            delegate.checkServerTrusted(chain, authType, NO_SOCKET.equals(behavior) ? null : engine);
            rejectIfRequested();
        }

        private void rejectIfRequested() throws CertificateException {
            if (REJECT_AFTER.equals(behavior)) {
                throw new CertificateException("pinning failed");
            }
        }
    }
}
