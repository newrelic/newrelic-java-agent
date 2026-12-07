/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestRunner;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SNIServerName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;
import java.io.Closeable;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.Socket;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

final class TlsTestSupport {

    private static final char[] PASSWORD = "changeit".toCharArray();
    private static SSLContext engineContext;

    private TlsTestSupport() {
    }

    static List<Map<String, Object>> flushAndGet(String eventType) {
        TlsEvents.flush();
        Collection<Event> events = InstrumentationTestRunner.getIntrospector().getCustomEvents(eventType);
        if (events == null) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> attributes = new ArrayList<>();
        for (Event event : events) {
            attributes.add(event.getAttributes());
        }
        return attributes;
    }

    static void reset() {
        TlsEvents.flush();
        TlsEvents.window.set(new TlsEvents.Window(System.currentTimeMillis()));
        InstrumentationTestRunner.getIntrospector().clear();
    }

    static void handshake(int port, String protocol, TrustManager trustManager) throws Exception {
        handshake(port, protocol, trustManager, null);
    }

    static void handshake(int port, String protocol, TrustManager trustManager, String serverName) throws Exception {
        handshake(port, protocol, trustManager, serverName, null);
    }

    static void handshake(int port, String protocol, TrustManager trustManager, String serverName, String[] namedGroups)
            throws Exception {
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, new TrustManager[] { trustManager }, null);
        try (SSLSocket socket = (SSLSocket) context.getSocketFactory().createSocket("localhost", port)) {
            SSLParameters parameters = socket.getSSLParameters();
            parameters.setProtocols(new String[] { protocol });
            if (serverName != null) {
                parameters.setServerNames(Collections.<SNIServerName>singletonList(new SNIHostName(serverName)));
            }
            if (namedGroups != null) {
                setNamedGroups(parameters, namedGroups);
            }
            socket.setSSLParameters(parameters);
            socket.startHandshake();
        }
    }

    // setNamedGroups is absent before JDK 20, and the test sources compile for Java 8.
    static boolean hasMethod(String name, Class<?>... parameterTypes) {
        try {
            SSLParameters.class.getMethod(name, parameterTypes);
            return true;
        } catch (NoSuchMethodException absent) {
            return false;
        }
    }

    private static void setNamedGroups(SSLParameters parameters, String[] namedGroups) throws Exception {
        Method setter = SSLParameters.class.getMethod("setNamedGroups", String[].class);
        setter.invoke(parameters, new Object[] { namedGroups });
    }

    static SSLEngine engine(String host, int port) throws Exception {
        if (engineContext == null) {
            engineContext = SSLContext.getInstance("TLS");
            engineContext.init(null, new TrustManager[] { new AcceptingTrustManager() }, null);
        }
        return engineContext.createSSLEngine(host, port);
    }

    static final class Server implements Closeable {
        private final SSLServerSocket serverSocket;

        Server(TestCertificates.Issued identity, X509Certificate... chain) throws Exception {
            KeyStore keyStore = KeyStore.getInstance("JKS");
            keyStore.load(null, null);
            keyStore.setKeyEntry("server", identity.keyPair.getPrivate(), PASSWORD, chain);
            KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagers.init(keyStore, PASSWORD);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keyManagers.getKeyManagers(), null, null);
            serverSocket = (SSLServerSocket) context.getServerSocketFactory().createServerSocket(0);
            serverSocket.setEnabledProtocols(new String[] { "TLSv1.3", "TLSv1.2" });
            Thread acceptor = new Thread(new Runnable() {
                @Override
                public void run() {
                    acceptLoop();
                }
            }, "tls-test-server");
            acceptor.setDaemon(true);
            acceptor.start();
        }

        int port() {
            return serverSocket.getLocalPort();
        }

        private void acceptLoop() {
            while (!serverSocket.isClosed()) {
                try (SSLSocket socket = (SSLSocket) serverSocket.accept()) {
                    socket.startHandshake();
                    socket.getInputStream().read();
                } catch (IOException ignored) {
                    // The client closes each connection right after its handshake, or rejects the server certificate.
                }
            }
        }

        @Override
        public void close() throws IOException {
            serverSocket.close();
        }
    }

    // The test runner has no Instrumentation instance, so it cannot weave bootstrap classes such as
    // X509ExtendedTrustManager. These trust managers call TlsEvents where the woven checkServerTrusted does, after a
    // successful check. The weave itself is verified with the agent jar.
    static final class ChainTrustManager extends X509ExtendedTrustManager {
        private final X509ExtendedTrustManager delegate;

        ChainTrustManager(X509Certificate... anchors) throws Exception {
            KeyStore trustStore = KeyStore.getInstance("JKS");
            trustStore.load(null, null);
            for (int i = 0; i < anchors.length; i++) {
                trustStore.setCertificateEntry("anchor" + i, anchors[i]);
            }
            TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            factory.init(trustStore);
            delegate = (X509ExtendedTrustManager) factory.getTrustManagers()[0];
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
            delegate.checkClientTrusted(chain, authType, socket);
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
            delegate.checkServerTrusted(chain, authType, socket);
            TlsEvents.recordTrustedServer(socket, chain);
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
            delegate.checkClientTrusted(chain, authType, engine);
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
            delegate.checkServerTrusted(chain, authType, engine);
            TlsEvents.recordTrustedServer(engine, chain);
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            delegate.checkClientTrusted(chain, authType);
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            delegate.checkServerTrusted(chain, authType);
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return delegate.getAcceptedIssuers();
        }
    }

    static final class AcceptingTrustManager extends X509ExtendedTrustManager {
        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) {
            TlsEvents.recordTrustedServer(socket, chain);
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {
            TlsEvents.recordTrustedServer(engine, chain);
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
}
