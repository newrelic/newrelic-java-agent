/*
 *
 *  * Copyright 2020 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent;

import com.newrelic.agent.bridge.TransactionNamePriority;
import com.newrelic.agent.config.AgentConfig;
import com.newrelic.agent.config.AgentConfigFactory;
import com.newrelic.agent.config.CrossProcessConfig;
import com.newrelic.agent.config.DistributedTracingConfig;
import com.newrelic.agent.config.SpanEventsConfig;
import com.newrelic.agent.config.TransactionEventsConfig;
import com.newrelic.agent.dispatchers.Dispatcher;
import com.newrelic.agent.service.ServiceFactory;
import com.newrelic.agent.service.analytics.SpanEventsServiceImpl;
import com.newrelic.agent.stats.TransactionStats;
import com.newrelic.agent.trace.TransactionTraceService;
import com.newrelic.agent.tracers.ClassMethodSignature;
import com.newrelic.agent.tracers.OtherRootTracer;
import com.newrelic.agent.tracing.DistributedTracePayloadImpl;
import com.newrelic.agent.tracing.DistributedTraceService;
import com.newrelic.agent.tracing.SpanProxy;
import com.newrelic.agent.tracing.W3CTraceParent;
import com.newrelic.agent.transaction.PriorityTransactionName;
import com.newrelic.api.agent.HeaderType;
import com.newrelic.api.agent.MetricAggregator;
import com.newrelic.api.agent.Response;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class CrossProcessTransactionStateImplTest {

    @Mock
    CrossProcessConfig crossProcessConfig;
    @Mock
    Response response;
    @Mock
    Dispatcher dispatcher;
    @Mock
    Transaction tx;
    @Mock
    DistributedTracingConfig distributedTracingConfig;
    DistributedTraceService distributedTracingService;
    SpanEventsServiceImpl spanEventsService;
    @Mock
    SpanEventsConfig spanEventsConfig;
    @Mock
    TransactionEventsConfig transactionEventsConfig;
    @Mock
    AgentConfig agentConfig;
    @Mock
    TransactionActivity ta;
    TransactionStats stats = new TransactionStats();
    MockServiceManager serviceManager = new MockServiceManager();
    private final String accountId = "decafbad";
    private final String applicationId = "donkey";

    @Before
    public void setup() {
        distributedTracingService = mock(DistributedTraceService.class);
        spanEventsService = mock(SpanEventsServiceImpl.class);
        when(distributedTracingService.getAccountId()).thenReturn(accountId);
        when(distributedTracingService.getApplicationId()).thenReturn(applicationId);
        when(spanEventsService.isEnabled()).thenReturn(true);
        serviceManager.setConfigService(new MockConfigService(AgentConfigFactory.createAgentConfig(
                Collections.<String, Object>emptyMap(), Collections.<String, Object>emptyMap(), null)));
        serviceManager.setDistributedTraceService(distributedTracingService);
        serviceManager.setSpansEventService(spanEventsService);
        ServiceFactory.setServiceManager(serviceManager);

        MockitoAnnotations.initMocks(this);
    }

    @After
    public void tearDown() {
        ServiceFactory.setServiceManager(null);
    }


    // The following test used to cover the complex logic that tried to decide when to create and
    // send GUIDs based on the old "Beacon" logic. Eventually the Browser product replaced this with
    // a new and better implementation, so all the Agent support was ripped out sometime after the
    // 3.13.0 release of the Agent. This test was modified to suit; so it compiles and executes now,
    // and passes, but it's unclear what it's really testing.


    @Test
    public void testRendersBothHeaders() {
        CrossProcessTransactionStateImpl crossProcessTransactionState = setupTestForDistributedTracing(true);

        OutboundHeadersMap headers = new OutboundHeadersMap(HeaderType.HTTP);
        crossProcessTransactionState.populateRequestMetadata(headers, new OtherRootTracer(
                ta,
                new ClassMethodSignature("my.class", "methodname", "something"),
                "object",
                null
        ));
        assertTrue(headers.containsKey("newrelic"));
        assertTrue(headers.get("newrelic").length() > 0);
        assertTrue(headers.containsKey("traceparent"));
        assertTrue(headers.get("traceparent").length() > 0);
        assertTrue(headers.containsKey("tracestate"));
        assertTrue(headers.get("tracestate").length() > 0);
    }

    @Test
    public void testRendersJustW3CWhenNewRelicHeaderExcluded() {

        CrossProcessTransactionStateImpl crossProcessTransactionState = setupTestForDistributedTracing(false);

        OutboundHeadersMap headers = new OutboundHeadersMap(HeaderType.HTTP);
        crossProcessTransactionState.populateRequestMetadata(headers, new OtherRootTracer(
                ta,
                new ClassMethodSignature("my.class", "methodname", "something"),
                "object",
                null
        ));
        assertFalse(headers.containsKey("newrelic"));
        assertTrue(headers.containsKey("traceparent"));
        assertTrue(headers.get("traceparent").length() > 0);
        assertTrue(headers.containsKey("tracestate"));
        assertTrue(headers.get("tracestate").length() > 0);
    }

    private CrossProcessTransactionStateImpl setupTestForDistributedTracing(boolean includeNewRelicHeader) {
        String encodingKey = "test";
        String txGuid = "ee8e5ef1a374c0ec";

        DistributedTracePayloadImpl payload = DistributedTracePayloadImpl.createDistributedTracePayload("14", "15", txGuid, 1.678f);

        when(crossProcessConfig.isCrossApplicationTracing()).thenReturn(true);
        when(crossProcessConfig.getEncodingKey()).thenReturn(encodingKey);

        when(distributedTracingConfig.isEnabled()).thenReturn(true);
        when(distributedTracingConfig.isIncludeNewRelicHeader()).thenReturn(includeNewRelicHeader);

        when(spanEventsConfig.isEnabled()).thenReturn(true);
        when(transactionEventsConfig.isEnabled()).thenReturn(true);
        when(tx.getPriorityTransactionName()).thenReturn(
                PriorityTransactionName.create("Test", "TEST", TransactionNamePriority.NONE)
        );
        when(tx.getApplicationName()).thenReturn("TestApp");
        when(tx.getGuid()).thenReturn(txGuid);
        when(tx.createDistributedTracePayload(anyString())).thenReturn(payload);

        mockConfigFromTransaction();

        InboundHeaderState ihs = mock(InboundHeaderState.class);
        SpanProxy spanProxy = mock(SpanProxy.class);

        when(tx.getInboundHeaderState()).thenReturn(ihs);
        when(tx.sampled()).thenReturn(true);
        when(tx.getMetricAggregator()).thenReturn(mock(MetricAggregator.class));
        when(tx.getSpanProxy()).thenReturn(spanProxy);
        W3CTraceParent traceParent = new W3CTraceParent("1.0", "traceId123abc", "parentId987", 11);
        when(spanProxy.getInitiatingW3CTraceParent()).thenReturn(traceParent);
        when(spanProxy.getOutboundDistributedTracePayload()).thenReturn(payload);

        TransactionTraceService transactionTraceService = mock(TransactionTraceService.class);

        serviceManager.setTransactionTraceService(transactionTraceService);

        return CrossProcessTransactionStateImpl.create(tx);
    }

    private void mockConfigFromTransaction() {
        when(agentConfig.getDistributedTracingConfig()).thenReturn(distributedTracingConfig);
        when(tx.getAgentConfig()).thenReturn(agentConfig);
        when(tx.getCrossProcessConfig()).thenReturn(crossProcessConfig);

        when(agentConfig.getSpanEventsConfig()).thenReturn(spanEventsConfig);
        when(agentConfig.getTransactionEventsConfig()).thenReturn(transactionEventsConfig);
    }
}
