package com.newrelic.collector;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CollectorLifecycleTest {
    private MockCollector collector;
    private CollectorLifecycle lifecycle;
    private final AtomicInteger connectedCount = new AtomicInteger();
    private final AtomicInteger disconnectedCount = new AtomicInteger();

    @Before
    public void setUp() throws Exception {
        collector = new MockCollector();
        CollectorConfig config = CollectorConfig.builder("test-key&with=chars")
                .host("127.0.0.1").port(collector.port()).plainHttpForTesting(true).timeoutMillis(5000).build();
        CollectorClient client = CollectorClient.create(config, Logger.getLogger("test"));
        lifecycle = new CollectorLifecycle(client, new CollectorLifecycle.StartupOptionsSupplier() {
            @Override
            public Map<String, Object> get() {
                Map<String, Object> options = new HashMap<>();
                options.put("language", "java");
                return options;
            }
        }, new ConnectionListener() {
            @Override
            public void connected(ConnectResponse response) {
                connectedCount.incrementAndGet();
            }

            @Override
            public void disconnected() {
                disconnectedCount.incrementAndGet();
            }
        }, Logger.getLogger("test"), new int[] {0});
    }

    @After
    public void tearDown() {
        lifecycle.shutdown();
        collector.stop();
    }

    private void connect() throws InterruptedException {
        lifecycle.start();
        assertTrue("should connect to the mock collector", lifecycle.awaitConnected(10, TimeUnit.SECONDS));
    }

    @Test
    public void connectsAfterPreconnectAndParsesServerSettings() throws Exception {
        connect();
        ConnectResponse response = lifecycle.getConnectResponse();
        assertEquals("run-1", response.getRunId());
        assertEquals("GUID-1", response.getEntityGuid());
        assertEquals(833L, response.getHarvestLimit("log_event_data", 0));
        assertEquals(5000L, response.getReportPeriodMillis());
        assertEquals("spike", response.getOtlpResourceAttributes().get("tags.team"));
        assertEquals(1, collector.count("preconnect"));
        assertEquals(1, collector.count("connect"));
        assertEquals(1, connectedCount.get());
    }

    @Test
    public void connectRequestCarriesEncodedLicenseKeyButNoRunId() throws Exception {
        connect();
        String query = collector.requests().get(1).query;
        assertTrue(query, query.contains("license_key=test-key%26with%3Dchars"));
        assertFalse(query, query.contains("run_id"));
        assertTrue(collector.requests().get(1).body.contains("\"language\":\"java\""));
    }

    @Test
    public void dataSendsIncludeRunIdAndPayload() throws Exception {
        connect();
        SendResult result = lifecycle.send("log_event_data", Collections.singletonList("payload"));
        assertEquals(SendResult.SENT, result);
        MockCollector.Request last = collector.requests().get(collector.requests().size() - 1);
        assertTrue(last.query, last.query.contains("method=log_event_data"));
        assertTrue(last.query, last.query.contains("run_id=run-1"));
        assertEquals("[\"payload\"]", last.body);
    }

    @Test
    public void sendBeforeConnectReportsNotConnected() {
        assertEquals(SendResult.NOT_CONNECTED, lifecycle.send("span_event_data", Collections.emptyList()));
    }

    @Test
    public void serviceUnavailableKeepsDataForRetry() throws Exception {
        connect();
        collector.forceStatus("span_event_data", 503);
        assertEquals(SendResult.RETRY_LATER, lifecycle.send("span_event_data", Collections.emptyList()));
    }

    @Test
    public void otherClientErrorsDiscardData() throws Exception {
        connect();
        collector.forceStatus("span_event_data", 400);
        assertEquals(SendResult.DISCARD, lifecycle.send("span_event_data", Collections.emptyList()));
    }

    @Test
    public void payloadTooLargeResponseDiscardsData() throws Exception {
        connect();
        collector.forceStatus("span_event_data", 413);
        assertEquals(SendResult.DISCARD, lifecycle.send("span_event_data", Collections.emptyList()));
    }

    @Test
    public void restartResponseTriggersReconnectAndKeepsData() throws Exception {
        connect();
        collector.forceStatus("log_event_data", 409);
        assertEquals(SendResult.RETRY_LATER, lifecycle.send("log_event_data", Collections.emptyList()));
        collector.clearForcedStatus("log_event_data");
        long deadline = System.currentTimeMillis() + 10000;
        while (collector.count("connect") < 2 && System.currentTimeMillis() < deadline) {
            Thread.sleep(25);
        }
        assertEquals(2, collector.count("connect"));
    }

    @Test
    public void disconnectResponseStopsReportingAndNotifiesListener() throws Exception {
        connect();
        collector.forceStatus("log_event_data", 410);
        assertEquals(SendResult.DISCARD, lifecycle.send("log_event_data", Collections.emptyList()));
        assertEquals(1, disconnectedCount.get());
        assertEquals(SendResult.NOT_CONNECTED, lifecycle.send("log_event_data", Collections.emptyList()));
    }

    @Test
    public void oversizedPayloadIsDroppedBeforeSending() throws Exception {
        connect();
        StringBuilder big = new StringBuilder();
        java.util.Random random = new java.util.Random(7);
        // Random printable characters stay near 6 bits each after gzip, so 2M characters exceed the 1,000,000 byte limit.
        for (int i = 0; i < 2_000_000; i++) {
            big.append((char) ('0' + random.nextInt(64)));
        }
        long before = collector.count("log_event_data");
        assertEquals(SendResult.DISCARD, lifecycle.send("log_event_data", Collections.singletonList(big.toString())));
        assertEquals(before, collector.count("log_event_data"));
    }

    @Test
    public void connectFailureIsRetriedUntilCollectorRecovers() throws Exception {
        collector.forceStatus("preconnect", 503);
        lifecycle.start();
        Thread.sleep(300);
        assertFalse(lifecycle.isConnected());
        collector.clearForcedStatus("preconnect");
        assertTrue(lifecycle.awaitConnected(10, TimeUnit.SECONDS));
    }

    @Test
    public void shutdownSendsShutdownToCollector() throws Exception {
        connect();
        lifecycle.shutdown();
        assertEquals(1, collector.count("shutdown"));
        List<MockCollector.Request> requests = collector.requests();
        assertTrue(requests.get(requests.size() - 1).query.contains("run_id=run-1"));
    }
}
