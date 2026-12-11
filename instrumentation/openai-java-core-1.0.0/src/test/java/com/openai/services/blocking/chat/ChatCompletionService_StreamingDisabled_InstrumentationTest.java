/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking.chat;

import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.agent.introspec.TracedMetricData;
import com.newrelic.api.agent.Trace;
import com.openai.core.http.StreamResponse;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Map;

import static com.openai.services.blocking.chat.ChatCompletionServiceMock.MODEL;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.REQUEST_CONTENT;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_MESSAGE;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_SUMMARY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking.chat"}, configName = "llm_streaming_disabled.yml")
public class ChatCompletionService_StreamingDisabled_InstrumentationTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void setup() {
        introspector.clear();
    }

    @Test
    public void testStreamingDisabledEmitsNoLlmEvents() {
        StreamResponse<ChatCompletionChunk> result = createStreamingInTransaction();
        assertNull(result);

        String txnName = "OtherTransaction/Custom/com.openai.services.blocking.chat.ChatCompletionService_StreamingDisabled_InstrumentationTest/createStreamingInTransaction";
        Map<String, TracedMetricData> metrics = introspector.getMetricsForTransaction(txnName);
        assertEquals(1, introspector.getTransactionEvents(txnName).size());
        assertTrue(metrics.containsKey("Llm/completion/OpenAI/createStreaming"));

        Map<String, TracedMetricData> unscopedMetrics = introspector.getUnscopedMetrics();
        assertTrue(unscopedMetrics.containsKey("Supportability/Java/ML/OpenAI/1.0.0"));
        assertTrue(unscopedMetrics.containsKey("Supportability/Java/ML/Streaming/Disabled"));

        assertEquals(0, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(0, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());

    }

    @Trace(dispatcher = true)
    private StreamResponse<ChatCompletionChunk> createStreamingInTransaction() {
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .build();
        return new ChatCompletionServiceMock().createStreaming(params);
    }
}
