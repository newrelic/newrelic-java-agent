/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking.chat;

import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Trace;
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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking.chat"}, configName = "llm_record_content_disabled.yml")
public class ChatCompletionService_RecordContentDisabled_InstrumentationTest {

    private static final ChatCompletionServiceMock CHAT_COMPLETION_SERVICE = new ChatCompletionServiceMock();
    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void before() {
        introspector.clear();
    }

    @Test
    public void testRecordContentDisabledOmitsContent() {
        createInTransaction();

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());

        Map<String, Object> summaryAttributes = summary.getAttributes();
        assertEquals("openai", summaryAttributes.get("vendor"));
        assertEquals(MODEL, summaryAttributes.get("request.model"));

        for (Event message : introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE)) {
            Map<String, Object> attributes = message.getAttributes();
            assertFalse(attributes.containsKey("content"));
            assertEquals("openai", attributes.get("vendor"));
            assertNotNull(attributes.get("role"));
            assertNotNull(attributes.get("sequence"));
            assertNotNull(attributes.get("is_response"));
        }
    }

    @Trace(dispatcher = true)
    private void createInTransaction() {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .build();
        CHAT_COMPLETION_SERVICE.create(params);
    }
}
