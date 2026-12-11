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
import com.newrelic.api.agent.Trace;
import com.openai.core.http.StreamResponse;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static com.openai.services.blocking.chat.ChatCompletionServiceMock.MODEL;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.REQUEST_CONTENT;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_MESSAGE;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_SUMMARY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking.chat"}, configName = "llm_disabled_server_side.yml")
public class ChatCompletionService_AiMonitoringDisabled_InstrumentationTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void before() {
        introspector.clear();
    }

    @Test
    public void testAiMonitoringDisabledEmitsNoEvents() {
        createInTransaction();

        assertEquals(0, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(0, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
    }

    @Test
    public void testAiMonitoringDisabledEmitsNoStreamingEvents() {
        StreamResponse<ChatCompletionChunk> result = createStreamingInTransaction();
        assertNull(result);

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

    @Trace(dispatcher = true)
    private void createInTransaction() {
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .build();
        new ChatCompletionServiceMock().create(params);
    }
}
