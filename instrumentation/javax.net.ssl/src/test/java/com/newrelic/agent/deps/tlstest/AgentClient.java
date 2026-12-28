/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.deps.tlstest;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;

/**
 * Stands in for the agent's shaded HTTP and gRPC clients, which live under {@code com.newrelic.agent.deps}.
 */
public final class AgentClient {

    private AgentClient() {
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
