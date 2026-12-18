/*
 *
 *  * Copyright 2020 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.introspec;

import java.io.Closeable;
import java.net.URI;
import java.net.URISyntaxException;

import com.newrelic.agent.introspec.internal.HttpServerLocator;

/**
 * This can be used to test external calls with or without a transaction on the server.
 * 
 * In a unit test, get the HttpTestServer from the {@link HttpServerLocator} using the createAndStart method. Get URI
 * for your connection using getEndPoint. Then make your request to that endpoint.
 */
public interface HttpTestServer extends Closeable {
    /**
     * Set this header to cause a pause for the amount of ms in the value.
     */
    String SLEEP_MS_HEADER_KEY = "sleep-time";

    /**
     * By default the server names the transaction and registers the request.
     * Set this header to false to skip that, which is useful for testing external http servers.
     */
    String SET_TRANSACTION_NAME = "set-transaction-name";

    /**
     * By default the server will not accept distributed trace payloads.
     * Set this header to true to accept the incoming distributed trace payload.
     */
    String ACCEPT_DISTRIBUTED_TRACE_PAYLOAD = "accept-distributed-trace-payload";

    /**
     * Set this url parameter to *not* start a transaction within the test server
     */
    String NO_TRANSACTION = "no-transaction";

    String DISTRIBUTED_TRACE_ENDPOINTS = "distributed-trace-endpoints";
    
    void shutdown();

    URI getEndPoint() throws URISyntaxException;

    String getServerTransactionName();
}
