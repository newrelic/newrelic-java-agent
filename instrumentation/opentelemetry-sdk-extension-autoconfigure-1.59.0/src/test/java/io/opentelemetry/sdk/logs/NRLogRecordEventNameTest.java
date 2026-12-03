/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package io.opentelemetry.sdk.logs;

import com.newrelic.agent.bridge.Agent;
import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.logging.LogAttributeKey;
import com.newrelic.agent.bridge.logging.LogAttributeType;
import com.newrelic.api.agent.Config;
import com.newrelic.api.agent.Logs;
import com.newrelic.api.agent.NewRelic;
import io.opentelemetry.api.logs.Logger;
import io.opentelemetry.api.logs.Severity;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.resources.Resource;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class NRLogRecordEventNameTest {

    private Agent originalAgent;
    private MockedStatic<NewRelic> newRelicMock;
    private Logs logSender;
    private final List<ReadWriteLogRecord> emitted = new ArrayList<>();

    @Before
    public void setup() {
        originalAgent = AgentBridge.agent;
        Agent agent = mock(Agent.class);
        logSender = mock(Logs.class);
        when(agent.getLogSender()).thenReturn(logSender);
        AgentBridge.agent = agent;

        // Return the supplied default for every config lookup so application_logging is enabled with default settings.
        Config config = mock(Config.class);
        when(config.getValue(anyString(), any())).thenAnswer(invocation -> invocation.getArgument(1));
        com.newrelic.api.agent.Agent apiAgent = mock(com.newrelic.api.agent.Agent.class);
        when(apiAgent.getConfig()).thenReturn(config);
        newRelicMock = mockStatic(NewRelic.class);
        newRelicMock.when(NewRelic::getAgent).thenReturn(apiAgent);
    }

    @After
    public void tearDown() {
        AgentBridge.agent = originalAgent;
        newRelicMock.close();
    }

    @Test
    public void eventNameIsExposedOnLogRecordData() {
        buildLogger().logRecordBuilder().setBody("message").setEventName("my.event").emit();

        assertEquals(1, emitted.size());
        assertEquals("my.event", emitted.get(0).toLogRecordData().getEventName());
    }

    @Test
    public void eventNameIsNullWhenNotSet() {
        buildLogger().logRecordBuilder().setBody("message").emit();

        assertEquals(1, emitted.size());
        assertNull(emitted.get(0).toLogRecordData().getEventName());
    }

    @Test
    public void eventNameIsReportedOnLogEvent() {
        buildLogger().logRecordBuilder()
                .setBody("message")
                .setSeverity(Severity.INFO)
                .setEventName("my.event")
                .emit();

        Map<LogAttributeKey, ?> logEvent = capturedLogEvent();
        assertEquals("my.event", logEvent.get(new LogAttributeKey("event.name", LogAttributeType.AGENT)));
    }

    @Test
    public void eventNameIsOmittedFromLogEventWhenNotSet() {
        buildLogger().logRecordBuilder().setBody("message").emit();

        assertFalse(containsEventName(capturedLogEvent()));
    }

    @Test
    public void emptyEventNameIsOmittedFromLogEvent() {
        buildLogger().logRecordBuilder().setBody("message").setEventName("").emit();

        assertFalse(containsEventName(capturedLogEvent()));
    }

    @Test
    public void noLogEventIsRecordedForEventNameWithoutBody() {
        buildLogger().logRecordBuilder().setEventName("my.event").emit();

        verify(logSender, never()).recordLogEvent(anyMap());
    }

    private boolean containsEventName(Map<LogAttributeKey, ?> logEvent) {
        for (LogAttributeKey key : logEvent.keySet()) {
            if ("event.name".equals(key.getKey())) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private Map<LogAttributeKey, ?> capturedLogEvent() {
        ArgumentCaptor<Map<LogAttributeKey, ?>> captor = ArgumentCaptor.forClass(Map.class);
        verify(logSender).recordLogEvent(captor.capture());
        return captor.getValue();
    }

    private Logger buildLogger() {
        LogRecordProcessor processor = new LogRecordProcessor() {
            @Override
            public void onEmit(Context context, ReadWriteLogRecord logRecord) {
                emitted.add(logRecord);
            }
        };
        return new TestLoggerBuilder("test")
                .addLogRecordProcessor(processor)
                .setResource(Resource.getDefault())
                .build();
    }
}
