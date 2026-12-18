/*
 *
 *  * Copyright 2020 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.instrumentation;

import com.newrelic.agent.introspec.ExternalRequest;
import com.newrelic.agent.introspec.HttpTestServer;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.agent.introspec.MetricsHelper;
import com.newrelic.agent.introspec.TransactionEvent;
import com.newrelic.agent.introspec.internal.HttpServerRule;
import com.newrelic.api.agent.Trace;
import org.junit.AfterClass;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Collection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "org.springframework" })
public class WebClientTest {

    private static final int TIMEOUT = 3000;

    @ClassRule
    public static HttpServerRule server = new HttpServerRule();
    private static URI endpoint;
    private static URI nonCatEndpoint;
    private static String host;

    @BeforeClass
    public static void before() {
        // This is here to prevent reactor.util.ConsoleLogger output from taking over your screen
        System.setProperty("reactor.logging.fallback", "JDK");
        try {
            endpoint = server.getEndPoint();
            nonCatEndpoint = new URI(server.getEndPoint().toString() + "?no-transaction=true");
            host = endpoint.getHost();
        } catch (URISyntaxException e) {
            e.printStackTrace();
        }
    }

    @AfterClass
    public static void after() {
        server.shutdown();
    }

    @Test
    public void testRequest() {
        final String response = makeGetRequest(nonCatEndpoint).block().bodyToMono(String.class).block();
        assertEquals("<html><body><h1>SuccessfulResponse</h1>\n</body></html>\n", response);

        String txnName = "OtherTransaction/Custom/com.nr.instrumentation.WebClientTest/makeGetRequest";
        validateOutcomes(txnName);
    }

    @Test
    public void testBaseUrlRequest() {
        final String response = makeBaseUrlGetRequest(nonCatEndpoint).block().bodyToMono(String.class).block();
        assertEquals("<html><body><h1>SuccessfulResponse</h1>\n</body></html>\n", response);

        String txnName = "OtherTransaction/Custom/com.nr.instrumentation.WebClientTest/makeBaseUrlGetRequest";
        validateOutcomes(txnName);
    }

    @Test
    public void testRetrieve() {
        final String response = makeRetrieveRequest(nonCatEndpoint).bodyToMono(String.class).block();
        assertEquals("<html><body><h1>SuccessfulResponse</h1>\n</body></html>\n", response);

        String txnName = "OtherTransaction/Custom/com.nr.instrumentation.WebClientTest/makeRetrieveRequest";
        validateOutcomes(txnName);
    }

    @Test
    public void testDelete() {
        final String response = makeDeleteRequest(nonCatEndpoint).block().bodyToMono(String.class).block();
        assertEquals("<html><body><h1>SuccessfulResponse</h1>\n</body></html>\n", response);

        String txnName = "OtherTransaction/Custom/com.nr.instrumentation.WebClientTest/makeDeleteRequest";
        validateOutcomes(txnName);
    }

    @Test
    public void testPost() {
        final String response = makePostRequest(nonCatEndpoint).block().bodyToMono(String.class).block();
        assertEquals("<html><body><h1>SuccessfulResponse</h1>\n</body></html>\n", response);

        String txnName = "OtherTransaction/Custom/com.nr.instrumentation.WebClientTest/makePostRequest";
        validateOutcomes(txnName);
    }

    @Test
    public void testError() throws URISyntaxException {
        URI fakeUri = new URI("http://www.notarealhostbrosef.bro");
        try {
            makeGetRequest(fakeUri).block().bodyToMono(String.class).block();
        } catch (Exception e) {
        }

        Introspector introspector = InstrumentationTestRunner.getIntrospector();
        assertEquals(1, introspector.getFinishedTransactionCount(TIMEOUT));
        final String txnName = introspector.getTransactionNames().iterator().next();
        // creates a scoped (and unscoped)
        Assert.assertEquals(1,
                MetricsHelper.getScopedMetricCount(txnName, "External/UnknownHost/Spring-WebClient/failed"));
        Assert.assertEquals(1, MetricsHelper.getUnscopedMetricCount("External/UnknownHost/Spring-WebClient/failed"));

        // Unknown hosts generate no external rollups
        Assert.assertEquals(0, MetricsHelper.getUnscopedMetricCount("External/allOther"));
        Assert.assertEquals(0, MetricsHelper.getUnscopedMetricCount("External/all"));
    }

    @Trace(dispatcher = true)
    public Mono<ClientResponse> makeGetRequest(URI uri) {
        WebClient webClient = WebClient.builder().build();
        return webClient.get().uri(uri).exchange();
    }

    @Trace(dispatcher = true)
    public Mono<ClientResponse> makeBaseUrlGetRequest(URI uri) {
        WebClient webClient = WebClient.builder().baseUrl(uri.toString()).build();
        return webClient.get().exchange();
    }
    @Trace(dispatcher = true)
    public Mono<ClientResponse> makePostRequest(URI uri) {
        WebClient webClient = WebClient.builder().build();
        return webClient.post().uri(uri).exchange();
    }

    @Trace(dispatcher = true)
    public Mono<ClientResponse> makeDeleteRequest(URI uri) {
        WebClient webClient = WebClient.builder().build();
        return webClient.delete().uri(uri).exchange();
    }

    @Trace(dispatcher = true)
    public WebClient.ResponseSpec makeRetrieveRequest(URI uri) {
        WebClient webClient = WebClient.builder().build();
        return webClient.get().uri(uri).retrieve();
    }

    private void validateOutcomes(String txnName) {
        final Introspector introspector = InstrumentationTestRunner.getIntrospector();
        assertEquals(1, introspector.getFinishedTransactionCount(TIMEOUT));
        assertTrue(introspector.getTransactionNames().contains(txnName));

        Collection<ExternalRequest> externalRequests = introspector.getExternalRequests(txnName);
        Assert.assertEquals(1, externalRequests.size());
        ExternalRequest externalRequest = externalRequests.iterator().next();
        Assert.assertEquals("Spring-WebClient", externalRequest.getLibrary());
        Assert.assertEquals("exchange", externalRequest.getOperation());

        Assert.assertEquals(1,
                MetricsHelper.getScopedMetricCount(txnName, "External/" + host + "/Spring-WebClient/exchange"));
        Assert.assertEquals(1, MetricsHelper.getUnscopedMetricCount("External/" + host + "/Spring-WebClient/exchange"));

        // external rollups
        Assert.assertEquals(1, MetricsHelper.getUnscopedMetricCount("External/" + host + "/all"));
        Assert.assertEquals(1, MetricsHelper.getUnscopedMetricCount("External/allOther"));
        Assert.assertEquals(1, MetricsHelper.getUnscopedMetricCount("External/all"));

        Collection<TransactionEvent> transactionEvents = introspector.getTransactionEvents(txnName);
        Assert.assertEquals(1, transactionEvents.size());
        TransactionEvent transactionEvent = transactionEvents.iterator().next();
        Assert.assertEquals(1, transactionEvent.getExternalCallCount());
        Assert.assertTrue(transactionEvent.getExternalDurationInSec() > 0);
    }
}