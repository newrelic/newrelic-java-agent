/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.async.chat;

import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Trace;
import com.openai.core.http.AsyncStreamResponse;
import com.openai.errors.OpenAIException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.services.blocking.chat.ChatCompletionTestUtil;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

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
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.async"}, configName = "llm_enabled.yml")
public class ChatCompletionServiceAsync_InstrumentationTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void before() {
        introspector.clear();
    }

    @Test
    public void testCreateChatCompletionAsync() throws Exception {
        ChatCompletion result = createInTransactionAsync().get();

        assertNotNull(result);
        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(5));

        String txnName = "OtherTransaction/Custom/com.openai.services.async.chat.ChatCompletionServiceAsync_InstrumentationTest/createInTransactionAsync";
        assertEquals(1, introspector.getTransactionEvents(txnName).size());
        assertTrue(introspector.getMetricsForTransaction(txnName).containsKey("Llm/completion/OpenAI/create"));

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
    }

    @Test
    public void testChatCompletionAsyncSummaryAndMessageAttributes() throws Exception{
        createChatCompletionAttributesCheckAsync().get();
        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(5));

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        ChatCompletionTestUtil.assertLlmChatCompletionSummaryAttributes(summary, MODEL, RESPONSE_MODEL, FINISH_REASON);
    }

    @Test
    public void testChatCompletionAsyncServiceException() throws Exception {
        try {
            createInTransactionAsyncWithException(buildBadRequestException()).get();
            fail("weave should rethrow");
        } catch (ExecutionException | InterruptedException expected) { }

        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(5));
    }

    @Test
    public void testCreateStreamingChatCompletionAsync() {
        List<ChatCompletionChunk> received = new ArrayList<>();
        AsyncStreamResponse<ChatCompletionChunk> streamResponse = createStreamingInTransactionAsync();
        streamResponse.subscribe(new AsyncStreamResponse.Handler<ChatCompletionChunk>() {

            @Override
            public void onNext(ChatCompletionChunk chunk) {
                received.add(chunk);
            }
        });

        assertEquals(5, received.size());
        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(5));

        String txnName = "OtherTransaction/Custom/com.openai.services.async.chat.ChatCompletionServiceAsync_InstrumentationTest/createStreamingInTransactionAsync";

        assertEquals(1, introspector.getTransactionEvents(txnName).size());
        assertTrue(introspector.getMetricsForTransaction(txnName).containsKey("Llm/completion/OpenAI/createStreaming"));
        assertTrue(introspector.getUnscopedMetrics().containsKey("Supportability/Java/ML/OpenAI/1.0.0"));
        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
    }

    @Test
    public void testStreamingChatCompletionAsyncSummaryAndMessageAttributes() {
        AsyncStreamResponse<ChatCompletionChunk> streamResponse = createStreamingAttributesCheckAsync();
        streamResponse.subscribe(new AsyncStreamResponse.Handler<ChatCompletionChunk>() {
            @Override
            public void onNext(ChatCompletionChunk chatCompletionChunk) { }
        });
        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(5));

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        Map<String, Object> summaryAttributes = summary.getAttributes();

        // request_id and response.headers are never captured for async streaming, we decorate the AsyncStreamResponse
        // directly and never touch the withRawResponse to get those headers, since it's an internal only class
        assertFalse(summaryAttributes.containsKey("request_id"));
        assertFalse(summaryAttributes.containsKey("response.headers.ratelimitLimitRequests"));
        assertEquals(MODEL, summaryAttributes.get("request.model"));
        assertEquals(RESPONSE_MODEL, summaryAttributes.get("response.model"));
        assertEquals(FINISH_REASON, summaryAttributes.get("response.choices.finish_reason"));
        assertEquals(2, summaryAttributes.get("response.number_of_messages"));
        assertTrue(((Integer) summaryAttributes.get("time_to_first_token")) >= 0);

        Iterator<Event> messages = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator();
        ChatCompletionTestUtil.assertAsyncStreamingChatCompletionMessageAttributes(messages.next(), REQUEST_CONTENT, "user", 0, false);
        ChatCompletionTestUtil.assertAsyncStreamingChatCompletionMessageAttributes(messages.next(), RESPONSE_CONTENT, "assistant", 1, true);
    }

    @Trace(dispatcher = true)
    private CompletableFuture<ChatCompletion> createInTransactionAsync() {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .temperature(0.7)
                .maxCompletionTokens(100L)
                .build();
        return new ChatCompletionServiceAsyncMock().create(params);
    }

    @Trace(dispatcher = true)
    private CompletableFuture<ChatCompletion> createInTransactionAsyncWithException(OpenAIException openAIException) {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .temperature(0.7)
                .maxCompletionTokens(100L)
                .build();
        return new ChatCompletionServiceAsyncMock(openAIException).create(params);
    }

    @Trace(dispatcher = true)
    private AsyncStreamResponse<ChatCompletionChunk> createStreamingInTransactionAsync() {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .temperature(0.7)
                .maxCompletionTokens(100L)
                .build();
        return new ChatCompletionServiceAsyncMock().createStreaming(params);
    }

    @Trace(dispatcher = true)
    private CompletableFuture<ChatCompletion> createChatCompletionAttributesCheckAsync() {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .temperature(0.7)
                .maxCompletionTokens(100L)
                .build();
        return new ChatCompletionServiceAsyncMock().create(params);
    }

    @Trace(dispatcher = true)
    private AsyncStreamResponse<ChatCompletionChunk> createStreamingAttributesCheckAsync() {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .temperature(0.7)
                .maxCompletionTokens(100L)
                .build();
        return new ChatCompletionServiceAsyncMock().createStreaming(params);
    }
}