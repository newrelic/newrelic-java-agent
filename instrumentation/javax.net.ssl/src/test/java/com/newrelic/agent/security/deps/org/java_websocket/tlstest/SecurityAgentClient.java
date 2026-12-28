/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.security.deps.org.java_websocket.tlstest;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;

/**
 * Stands in for the security agent's WebSocket client, which the security agent relocates to
 * {@code com.newrelic.agent.security.deps.org.java_websocket}.
 */
public final class SecurityAgentClient {

    private SecurityAgentClient() {
    }

    public static void handshake(int port, TrustManager trustManager) throws Exception {
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, new TrustManager[] { trustManager }, null);
        try (SSLSocket socket = (SSLSocket) context.getSocketFactory().createSocket("localhost", port)) {
            socket.setEnabledProtocols(new String[] { "TLSv1.2" });
            socket.startHandshake();
        }
    }
}
