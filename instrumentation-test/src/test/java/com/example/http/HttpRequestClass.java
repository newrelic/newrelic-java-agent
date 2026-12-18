/*
 *
 *  * Copyright 2020 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.example.http;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.net.URI;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.external.ExternalMetrics;
import com.newrelic.agent.deps.org.apache.http.client.ClientProtocolException;
import com.newrelic.agent.deps.org.apache.http.client.methods.CloseableHttpResponse;
import com.newrelic.agent.deps.org.apache.http.client.methods.HttpUriRequest;
import com.newrelic.agent.deps.org.apache.http.client.methods.RequestBuilder;
import com.newrelic.agent.deps.org.apache.http.impl.client.CloseableHttpClient;
import com.newrelic.agent.deps.org.apache.http.impl.client.HttpClientBuilder;
import com.newrelic.api.agent.Trace;

public class HttpRequestClass {

    @Trace(dispatcher = true)
    public void performHttp(URI uri) {

        try {
            makeCall(uri);
        } catch (Exception e) {
            // do nothing
        }
    }

    @Trace
    public void makeCall(URI uri) throws ClientProtocolException, IOException {
        HttpUriRequest request = RequestBuilder.get().setUri(uri).build();
        CloseableHttpClient connection = HttpClientBuilder.create().build();
        CloseableHttpResponse response = connection.execute(request);
        assertEquals(200, response.getStatusLine().getStatusCode());
        ExternalMetrics.makeExternalComponentTrace(AgentBridge.getAgent().getTransaction(),
                AgentBridge.getAgent().getTracedMethod(), "localhost", "NewRelicApacheHttp", true,
                "http://localhost:8083", "GET");
    }
}
