/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import com.newrelic.agent.MetricNames;
import com.newrelic.agent.bridge.Agent;
import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.api.agent.Insights;
import com.newrelic.api.agent.weaver.internal.WeavePackageType;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import org.junit.Assume;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import javax.net.ssl.SSLHandshakeException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.Socket;
import java.net.SocketAddress;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "leave-me-alone" })
public class TlsEventsTest {

    private static TestCertificates.Issued rsaRoot;
    private static TestCertificates.Issued rsaLeaf;
    private static TestCertificates.Issued ecCertificate;
    private static TlsTestSupport.Server rsaServer;
    private static TlsTestSupport.Server ecServer;

    @BeforeClass
    public static void startServers() throws Exception {
        rsaRoot = TestCertificates.rsaRoot();
        rsaLeaf = TestCertificates.rsaLeaf(rsaRoot);
        ecCertificate = TestCertificates.ecSelfSigned();
        rsaServer = new TlsTestSupport.Server(rsaLeaf, rsaLeaf.certificate, rsaRoot.certificate);
        ecServer = new TlsTestSupport.Server(ecCertificate, ecCertificate.certificate);
    }

    @AfterClass
    public static void stopServers() throws Exception {
        rsaServer.close();
        ecServer.close();
    }

    @Before
    public void reset() {
        TlsTestSupport.reset();
    }

    @Test
    public void rsaChainOverTls13() throws Exception {
        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", new TlsTestSupport.ChainTrustManager(rsaRoot.certificate));

        List<Map<String, Object>> connections = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT);
        assertEquals(1, connections.size());
        Map<String, Object> connection = connections.get(0);
        assertEquals("localhost", connection.get("peerHostName"));
        assertEquals(rsaServer.port(), connection.get("peerPort"));
        assertEquals("TLSv1.3", connection.get("protocolVersion"));
        assertTrue(String.valueOf(connection.get("cipherSuite")).startsWith("TLS_AES_"));
        assertEquals(TestCertificates.RSA_LEAF_SUBJECT, connection.get("principalName"));
        assertEquals("java", connection.get("language"));

        List<Map<String, Object>> certificates = TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT);
        assertEquals(2, certificates.size());
        Map<String, Object> leaf = bySequence(certificates, 0);
        assertEquals("localhost", leaf.get("peerHostName"));
        assertEquals(rsaServer.port(), leaf.get("peerPort"));
        assertEquals(TestCertificates.RSA_LEAF_SUBJECT, leaf.get("principalName"));
        assertEquals(TestCertificates.RSA_ROOT_SUBJECT, leaf.get("issuerName"));
        assertEquals("10203040", leaf.get("serialNumber"));
        assertEquals("RSA", leaf.get("keyAlgorithm"));
        assertEquals(3072, leaf.get("keySize"));
        assertEquals("sha384WithRSAEncryption", leaf.get("signatureAlgorithm"));
        assertEquals(TestCertificates.NOT_AFTER_MILLIS, leaf.get("expiresEpochMillis"));
        long expirationInMillis = (Long) leaf.get("expirationInMillis");
        assertTrue(expirationInMillis > 0 && expirationInMillis <= TestCertificates.NOT_AFTER_MILLIS - System.currentTimeMillis() + 1000);
        assertEquals("java", leaf.get("language"));

        Map<String, Object> root = bySequence(certificates, 1);
        assertEquals(TestCertificates.RSA_ROOT_SUBJECT, root.get("principalName"));
        assertEquals(TestCertificates.RSA_ROOT_SUBJECT, root.get("issuerName"));
        assertEquals("abc", root.get("serialNumber"));
        assertEquals(3072, root.get("keySize"));
    }

    @Test
    public void ecCertificateOverTls12() throws Exception {
        TlsTestSupport.handshake(ecServer.port(), "TLSv1.2", new TlsTestSupport.ChainTrustManager(ecCertificate.certificate));

        List<Map<String, Object>> connections = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT);
        assertEquals(1, connections.size());
        assertEquals("TLSv1.2", connections.get(0).get("protocolVersion"));
        assertTrue(String.valueOf(connections.get(0).get("cipherSuite")).startsWith("TLS_ECDHE_ECDSA_"));
        assertEquals(TestCertificates.EC_SUBJECT, connections.get(0).get("principalName"));

        List<Map<String, Object>> certificates = TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT);
        assertEquals(1, certificates.size());
        Map<String, Object> certificate = certificates.get(0);
        assertEquals(0, certificate.get("sequence"));
        assertEquals("EC", certificate.get("keyAlgorithm"));
        assertEquals(384, certificate.get("keySize"));
        assertEquals("ecdsa-with-SHA384", certificate.get("signatureAlgorithm"));
        assertEquals("7f00", certificate.get("serialNumber"));
    }

    @Test
    public void repeatedHandshakesAreRecordedOncePerHour() throws Exception {
        TlsTestSupport.ChainTrustManager trustManager = new TlsTestSupport.ChainTrustManager(rsaRoot.certificate);
        for (int i = 0; i < 3; i++) {
            TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", trustManager);
        }
        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.2", trustManager);

        assertEquals(2, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
        assertEquals(4, TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).size());

        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", trustManager);
        assertEquals("a flush does not reset deduplication", 2, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());

        TlsEvents.window.set(new TlsEvents.Window(System.currentTimeMillis() - TlsEvents.DEDUP_WINDOW_MILLIS));
        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", trustManager);
        assertEquals("recorded again once the hour is over", 3, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
    }

    @Test
    public void untrustedServerIsNotRecorded() throws Exception {
        try {
            TlsTestSupport.handshake(ecServer.port(), "TLSv1.2", new TlsTestSupport.ChainTrustManager(rsaRoot.certificate));
            fail("handshake with an untrusted certificate should fail");
        } catch (SSLHandshakeException expected) {
        }

        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).isEmpty());
        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).isEmpty());
    }

    @Test
    public void newEventsAreCappedPerHourAcrossFlushes() throws Exception {
        TlsTestSupport.AcceptingTrustManager trustManager = new TlsTestSupport.AcceptingTrustManager();
        X509Certificate[] chain = { rsaLeaf.certificate, rsaRoot.certificate };
        for (int port = 1; port <= 30; port++) {
            trustManager.checkServerTrusted(chain, "RSA", TlsTestSupport.engine("host.example", port));
        }
        assertEquals(30, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
        assertEquals(60, TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).size());

        for (int port = 31; port <= 150; port++) {
            trustManager.checkServerTrusted(chain, "RSA", TlsTestSupport.engine("host.example", port));
        }
        List<Map<String, Object>> connections = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT);
        assertEquals("connections keep their own budget after certificates fill theirs at 50 connections",
                TlsEvents.MAX_NEW_EVENTS_PER_HOUR, connections.size());
        assertEquals("host.example", connections.get(0).get("peerHostName"));
        assertFalse(connections.get(0).containsKey("protocolVersion"));
        assertEquals(TlsEvents.MAX_NEW_EVENTS_PER_HOUR, TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).size());

        CountingSocket socket = new CountingSocket();
        trustManager.checkServerTrusted(chain, "RSA", socket);
        assertEquals("nothing is parsed once both budgets are spent", 0, socket.addressLookups);

        TlsEvents.window.set(new TlsEvents.Window(System.currentTimeMillis() - TlsEvents.DEDUP_WINDOW_MILLIS));
        trustManager.checkServerTrusted(chain, "RSA", socket);
        assertEquals(1, socket.addressLookups);
        assertEquals(TlsEvents.MAX_NEW_EVENTS_PER_HOUR + 1, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
    }

    @Test
    public void agentConnectionsAreNotRecorded() throws Exception {
        TlsTestSupport.ChainTrustManager trustManager = new TlsTestSupport.ChainTrustManager(rsaRoot.certificate);
        com.newrelic.agent.deps.tlstest.AgentClient.handshake(rsaServer.port(), trustManager);
        com.newrelic.agent.deps.tlstest.AgentClient.handshake(rsaServer.port(), trustManager);
        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).isEmpty());
        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).isEmpty());

        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.2", trustManager);
        List<Map<String, Object>> connections = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT);
        assertEquals("the application's connection to the same server is still recorded", 1, connections.size());
        assertEquals("TLSv1.2", connections.get(0).get("protocolVersion"));
        assertEquals(TestCertificates.RSA_LEAF_SUBJECT, connections.get(0).get("principalName"));
    }

    @Test
    public void securityAgentConnectionsAreNotRecorded() throws Exception {
        TlsTestSupport.ChainTrustManager trustManager = new TlsTestSupport.ChainTrustManager(rsaRoot.certificate);
        com.newrelic.agent.security.deps.org.java_websocket.tlstest.SecurityAgentClient.handshake(rsaServer.port(), trustManager);
        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).isEmpty());
        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).isEmpty());

        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.2", trustManager);
        assertEquals("the application's connection to the same server is still recorded", 1,
                TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
    }

    @Test
    public void flushDoesNotRecordTheApiSupportabilityMetric() throws Exception {
        // The introspector's Insights service does not record the metric, so this Insights does what InsightsServiceImpl does
        // when it stores a custom event, and then hands the event to the real one.
        final Agent realAgent = AgentBridge.agent;
        final Insights realInsights = realAgent.getInsights();
        final Insights metricRecordingInsights = (Insights) Proxy.newProxyInstance(Insights.class.getClassLoader(),
                new Class<?>[] { Insights.class }, new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                        if (method.getName().equals("recordCustomEvent")) {
                            MetricNames.recordApiSupportabilityMetric(MetricNames.SUPPORTABILITY_API_RECORD_CUSTOM_EVENT);
                        }
                        try {
                            return method.invoke(realInsights, args);
                        } catch (InvocationTargetException e) {
                            throw e.getCause();
                        }
                    }
                });
        AgentBridge.agent = (Agent) Proxy.newProxyInstance(Agent.class.getClassLoader(), new Class<?>[] { Agent.class },
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                        if (method.getName().equals("getInsights")) {
                            return metricRecordingInsights;
                        }
                        try {
                            return method.invoke(realAgent, args);
                        } catch (InvocationTargetException e) {
                            throw e.getCause();
                        }
                    }
                });
        try {
            TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", new TlsTestSupport.ChainTrustManager(rsaRoot.certificate));
            assertEquals(1, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
            assertFalse(API_METRIC + " must not be recorded for TLS events", hasApiMetric());
            assertEquals("the flush leaves the thread's API source as it found it", WeavePackageType.UNKNOWN,
                    AgentBridge.currentApiSource.get());

            AgentBridge.getAgent().getInsights().recordCustomEvent("AppEvent", Collections.<String, Object>singletonMap("a", "b"));
            assertTrue(API_METRIC + " is still recorded for an application call", hasApiMetric());
        } finally {
            AgentBridge.agent = realAgent;
        }
    }

    private static final String API_METRIC = "Supportability/API/RecordCustomEvent/API";

    private static boolean hasApiMetric() {
        return InstrumentationTestRunner.getIntrospector().getUnscopedMetrics().containsKey(API_METRIC);
    }

    @Test
    public void peerHostNameIsTheRequestedServerName() throws Exception {
        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", new TlsTestSupport.ChainTrustManager(rsaRoot.certificate), "sni.example");
        TlsTestSupport.handshake(ecServer.port(), "TLSv1.2", new TlsTestSupport.ChainTrustManager(ecCertificate.certificate));

        List<Map<String, Object>> connections = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT);
        assertEquals(2, connections.size());
        for (Map<String, Object> connection : connections) {
            Object expected = connection.get("peerPort").equals(rsaServer.port()) ? "sni.example" : "localhost";
            assertEquals(expected, connection.get("peerHostName"));
        }
    }

    @Test
    public void unknownPeerAttributesAreOmitted() throws Exception {
        new TlsTestSupport.AcceptingTrustManager().checkServerTrusted(new X509Certificate[] { ecCertificate.certificate }, "EC",
                TlsTestSupport.engine(null, -1));

        Map<String, Object> connection = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).get(0);
        assertFalse(connection.containsKey("peerHostName"));
        assertFalse(connection.containsKey("peerPort"));
    }

    @Test
    public void offeredGroupsFromSystemProperty() throws Exception {
        // JDK 20+ reports the group list from the socket's parameters, so the property is not the source there.
        Assume.assumeFalse(TlsTestSupport.hasMethod("getNamedGroups"));
        String previous = System.getProperty(OfferedGroups.NAMED_GROUPS_PROPERTY);
        System.setProperty(OfferedGroups.NAMED_GROUPS_PROPERTY, "x25519,secp384r1");
        try {
            TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", new TlsTestSupport.ChainTrustManager(rsaRoot.certificate));
        } finally {
            if (previous == null) {
                System.clearProperty(OfferedGroups.NAMED_GROUPS_PROPERTY);
            } else {
                System.setProperty(OfferedGroups.NAMED_GROUPS_PROPERTY, previous);
            }
        }

        Map<String, Object> connection = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).get(0);
        assertEquals("x25519,secp384r1", connection.get("offeredGroups"));
        assertEquals("system_property", connection.get("offeredGroupsSource"));
        assertEquals(false, connection.get("pqcHybridOffered"));
    }

    @Test
    public void offeredGroupsFromSocketParameters() throws Exception {
        Assume.assumeTrue(TlsTestSupport.hasMethod("setNamedGroups", String[].class));
        TlsTestSupport.ChainTrustManager trustManager = new TlsTestSupport.ChainTrustManager(rsaRoot.certificate);
        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", trustManager, null, new String[] { "x25519", "secp384r1" });

        Map<String, Object> connection = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).get(0);
        assertEquals("x25519,secp384r1", connection.get("offeredGroups"));
        assertEquals("parameters", connection.get("offeredGroupsSource"));
        assertEquals(false, connection.get("pqcHybridOffered"));
    }

    @Test
    public void tls12OnlyClientDoesNotOfferHybridGroups() throws Exception {
        // JDK 20+ reports the configured groups, hybrids included, even when TLS 1.3 is not enabled.
        Assume.assumeTrue(TlsTestSupport.hasMethod("getNamedGroups"));
        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.2", new TlsTestSupport.ChainTrustManager(rsaRoot.certificate));

        Map<String, Object> connection = TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).get(0);
        assertEquals("parameters", connection.get("offeredGroupsSource"));
        assertEquals(false, connection.get("pqcHybridOffered"));
        assertFalse(String.valueOf(connection.get("offeredGroups")).toUpperCase().contains("MLKEM"));
    }

    @Test
    public void internalErrorDoesNotReachTheApplication() throws Exception {
        Socket brokenSocket = new Socket() {
            @Override
            public SocketAddress getRemoteSocketAddress() {
                throw new IllegalStateException("broken socket");
            }
        };

        new TlsTestSupport.AcceptingTrustManager().checkServerTrusted(new X509Certificate[] { rsaLeaf.certificate }, "RSA", brokenSocket);

        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).isEmpty());
        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", new TlsTestSupport.ChainTrustManager(rsaRoot.certificate));
        assertEquals(1, TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).size());
    }

    private static final class CountingSocket extends Socket {
        int addressLookups;

        @Override
        public SocketAddress getRemoteSocketAddress() {
            addressLookups++;
            return null;
        }
    }

    private static Map<String, Object> bySequence(List<Map<String, Object>> certificates, int sequence) {
        for (Map<String, Object> certificate : certificates) {
            if (Integer.valueOf(sequence).equals(certificate.get("sequence"))) {
                return certificate;
            }
        }
        throw new AssertionError("no certificate with sequence " + sequence + " in " + certificates);
    }
}
