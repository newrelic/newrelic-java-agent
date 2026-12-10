/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking.chat;

import com.newrelic.agent.introspec.ErrorEvent;
import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.Trace;
import com.openai.core.http.StreamResponse;
import com.openai.errors.OpenAIException;
import com.openai.errors.OpenAIIoException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.newrelic.api.agent.NewRelic.addCustomParameter;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.FINISH_REASON;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.MODEL;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.REQUEST_CONTENT;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.RESPONSE_CONTENT;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.RESPONSE_MODEL;
import static com.openai.services.blocking.chat.ChatCompletionTestUtil.buildBadRequestException;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_MESSAGE;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_SUMMARY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking.chat"}, configName = "llm_enabled.yml")
public class ChatCompletionService_InstrumentationTest {
    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void before() {
        introspector.clear();
    }

    @Test
    public void testCreateChatCompletion() {
        ChatCompletion result = createInTransaction();
        String txnName = "OtherTransaction/Custom/com.openai.services.blocking.chat.ChatCompletionService_InstrumentationTest/createInTransaction";

        assertNotNull(result);
        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(5));
        assertEquals(1, introspector.getTransactionEvents(txnName).size());

        assertTrue(introspector.getMetricsForTransaction(txnName)
                .containsKey("Llm/completion/OpenAI/create"));

        assertTrue(introspector.getUnscopedMetrics()
                .containsKey("Supportability/Java/ML/OpenAI/1.0.0"));

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        ChatCompletionTestUtil.assertLlmChatCompletionSummaryAttributes(summary, MODEL, RESPONSE_MODEL, FINISH_REASON);

        Iterator<Event> messages = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator();
        ChatCompletionTestUtil.assertLlmChatCompletionMessageAttributes(messages.next(), REQUEST_CONTENT, "user", 0, false);
        ChatCompletionTestUtil.assertLlmChatCompletionMessageAttributes(messages.next(), RESPONSE_CONTENT, "assistant", 1, true);
    }

    @Test
    public void testChatCompletionServiceException() {
        try {
            createInTransaction(buildBadRequestException());
            fail("weave should rethrow");
        } catch (OpenAIException expected) { }

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertEquals(true, summary.getAttributes().get("error"));

        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttributes = errorEvent.getAttributes();
        assertEquals(400, errorAttributes.get("http.statusCode"));
        assertEquals("invalid_api_key", errorAttributes.get("error.code"));
        assertEquals("messages", errorAttributes.get("error.param"));
        assertFalse(((String) errorAttributes.get("completion_id")).isEmpty());
    }

    @Test
    public void testChatCompletionIOException() {
        try {
            createInTransaction(new OpenAIIoException("Connection reset", null));
            fail("weave should rethrow");
        } catch (OpenAIException expected) { }

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertEquals(true, summary.getAttributes().get("error"));

        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttributes = errorEvent.getAttributes();
        assertEquals(0, errorAttributes.get("http.statusCode"));
        assertFalse(errorAttributes.containsKey("error.code"));
        assertFalse(errorAttributes.containsKey("error.param"));
        assertFalse(((String) errorAttributes.get("completion_id")).isEmpty());
    }

    @Test
    public void testCreatesStreamingChatCompletion() {
        StreamResponse<ChatCompletionChunk> streamResponse = createStreamingInTransaction();
        List<ChatCompletionChunk> chunks = streamResponse.stream().collect(Collectors.toList());
        streamResponse.close();

        assertEquals(5, chunks.size());

        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(5));
        String txnName = "OtherTransaction/Custom/com.openai.services.blocking.chat.ChatCompletionService_InstrumentationTest/createStreamingInTransaction";
        assertTrue(introspector.getMetricsForTransaction(txnName).containsKey("Llm/completion/OpenAI/createStreaming"));
        assertTrue(introspector.getUnscopedMetrics().containsKey("Supportability/Java/ML/OpenAI/1.0.0"));
        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        ChatCompletionTestUtil.assertLlmChatCompletionSummaryAttributes(summary, MODEL, RESPONSE_MODEL, FINISH_REASON, true);

        Iterator<Event> messages = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator();
        ChatCompletionTestUtil.assertLlmChatCompletionMessageAttributes(messages.next(), REQUEST_CONTENT, "user", 0, false);
        ChatCompletionTestUtil.assertLlmChatCompletionMessageAttributes(messages.next(), RESPONSE_CONTENT, "assistant", 1, true);
    }

    @Test
    public void testStreamingMissingUsageOmitsUsageAttributes() {
        StreamResponse<ChatCompletionChunk> streamResponse = createStreamingInTransaction(ChatCompletionServiceMock.ResponseVariant.NO_USAGE);
        streamResponse.stream().collect(Collectors.toList());
        streamResponse.close();

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        Map<String, Object> summaryAttrs = summary.getAttributes();

        assertFalse(summaryAttrs.containsKey("response.usage.prompt_tokens"));
        assertFalse(summaryAttrs.containsKey("response.usage.completion_tokens"));
        assertFalse(summaryAttrs.containsKey("response.usage.total_tokens"));
        assertEquals(FINISH_REASON, summaryAttrs.get("response.choices.finish_reason"));
        assertEquals(2, summaryAttrs.get("response.number_of_messages"));

        for (Event message : introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE)) {
            assertFalse(message.getAttributes().containsKey("token_count"));
        }
    }

    @Test
    public void testStreamingMultiChoiceChatCompletion() {
        StreamResponse<ChatCompletionChunk> streamResponse = createStreamingInTransaction(ChatCompletionServiceMock.ResponseVariant.MULTI_CHOICE);
        streamResponse.stream().collect(Collectors.toList());
        streamResponse.close();

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        Map<String, Object> summaryAttrs = summary.getAttributes();

        assertEquals(3, summaryAttrs.get("response.number_of_messages"));
        assertEquals(FINISH_REASON, summaryAttrs.get("response.choices.finish_reason"));
        assertEquals(3,  introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());

        Iterator<Event> messages = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator();
        ChatCompletionTestUtil.assertLlmChatCompletionMessageAttributes(messages.next(), REQUEST_CONTENT, "user", 0, false);
        ChatCompletionTestUtil.assertLlmChatCompletionMessageAttributes(messages.next(), "Choice A", "assistant", 1, true);
        ChatCompletionTestUtil.assertLlmChatCompletionMessageAttributes(messages.next(), "Choice B", "assistant", 2, true);
    }

    @Test
    public void testStreamingChatCompletionServiceException() {
        try {
            createStreamingInTransaction(buildBadRequestException());
            fail("weave should rethrow");
        } catch (OpenAIException expectedException) { }

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertEquals(true, summary.getAttributes().get("error"));

        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttrs = errorEvent.getAttributes();
        assertEquals(400, errorAttrs.get("http.statusCode"));
        assertEquals("invalid_api_key",  errorAttrs.get("error.code"));
        assertEquals("messages",  errorAttrs.get("error.param"));
        assertFalse(((String) errorAttrs.get("completion_id")).isEmpty());

    }

    @Test
    public void testStreamingChatCompletionIOException() {
        try {
            createStreamingInTransaction(new OpenAIException("Connection reset", null));
            fail("weave should rethrow");
        } catch (OpenAIException expectedException) { }

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertEquals(true, summary.getAttributes().get("error"));

        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttrs = errorEvent.getAttributes();
        assertEquals(0, errorAttrs.get("http.statusCode"));
        assertFalse(errorAttrs.containsKey("error.code"));
        assertFalse(errorAttrs.containsKey("error.param"));
        assertFalse(((String) errorAttrs.get("completion_id")).isEmpty());
    }

    @Trace(dispatcher = true)
    private ChatCompletion createInTransaction() {
        return createInTransaction(ChatCompletionServiceMock.ResponseVariant.FULL);
    }

    @Trace(dispatcher = true)
    private void createInTransaction(OpenAIException openAIException) {
        addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .build();
        new ChatCompletionServiceMock(openAIException).create(params);
    }

    @Trace(dispatcher = true)
    private ChatCompletion createInTransaction(ChatCompletionServiceMock.ResponseVariant responseVariant) {
        addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .temperature(0.7)
                .maxCompletionTokens(100L)
                .build();
        return new ChatCompletionServiceMock(responseVariant).create(params);
    }

    @Trace(dispatcher = true)
    private StreamResponse<ChatCompletionChunk> createStreamingInTransaction() {
        addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .temperature(0.7)
                .maxCompletionTokens(100L)
                .build();

        return new ChatCompletionServiceMock().createStreaming(params);
    }

    @Trace(dispatcher = true)
    private StreamResponse<ChatCompletionChunk> createStreamingInTransaction(ChatCompletionServiceMock.ResponseVariant responseVariant) {
        addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .temperature(0.7)
                .maxCompletionTokens(100L)
                .build();

        return new ChatCompletionServiceMock(responseVariant).createStreaming(params);
    }

    @Trace(dispatcher = true)
    private void createStreamingInTransaction(OpenAIException openAIException) {
        addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .build();
        new ChatCompletionServiceMock(openAIException).create(params);
    }

}
