/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.chat;

import com.newrelic.agent.bridge.aimonitoring.LlmTokenCountCallbackHolder;
import com.newrelic.agent.introspec.ErrorEvent;
import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.LlmTokenCountCallback;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Token;
import com.newrelic.api.agent.Trace;
import com.openai.core.http.Headers;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.services.blocking.chat.ChatCompletionServiceMock;
import com.openai.services.blocking.chat.ChatCompletionTestUtil;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static com.openai.services.blocking.chat.ChatCompletionServiceMock.MODEL;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.REQUEST_CONTENT;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.REQUEST_ID;
import static com.openai.services.blocking.chat.ChatCompletionTestUtil.buildChatCompletion;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_MESSAGE;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_SUMMARY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking.chat"}, configName = "llm_enabled.yml")
public class ChatCompletionInvocationTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();


    @Before
    public void before() {
        introspector.clear();
    }

    @After
    public void after() {
        LlmTokenCountCallbackHolder.setLlmTokenCountCallback(null);
    }

    @Test
    public void testRecordLlmEventsAsyncWithInactiveTokenStillRecordsEvents() {
        ChatCompletionCreateParams params = buildParams();
        ChatCompletion chatCompletion = buildChatCompletion();

        ChatCompletionInvocation invocation = new ChatCompletionInvocation(
                Collections.emptyMap(), new HashMap<>(), params, chatCompletion, Headers.builder().build(), REQUEST_ID);

        Token inactiveToken = captureTokenAsLeaf();
        assertFalse("precondition: a token captured on a leaf tracer must be inactive", inactiveToken.isActive());

        invocation.recordLlmEventsAsync(System.currentTimeMillis(), inactiveToken);

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
    }

    @Test
    public void testRecordLlmEventsAsyncLinksActiveToken() {
        ChatCompletionCreateParams params = buildParams();
        ChatCompletion chatCompletion = buildChatCompletion();

        ChatCompletionInvocation invocation = new ChatCompletionInvocation(
                Collections.emptyMap(), new HashMap<>(), params, chatCompletion, Headers.builder().build(), REQUEST_ID);

        Token activeToken = captureActiveToken();
        assertTrue("precondition: a token captured on a non-leaf tracer must be active", activeToken.isActive());

        invocation.recordLlmEventsAsync(System.currentTimeMillis(), activeToken);

        assertFalse("token should be expired after linkAndExpire() run", activeToken.isActive());
    }

    @Test
    public void testCompletionServiceException() {

        recordInTransaction();

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertEquals(true, summary.getAttributes().get("error"));
        assertEquals(1, summary.getAttributes().get("response.number_of_messages"));

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
        Event message = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator().next();
        assertEquals(false, message.getAttributes().get("is_response"));

        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttributes = errorEvent.getAttributes();
        assertEquals(400, errorAttributes.get("http.statusCode"));
        assertEquals("invalid_api_key", errorAttributes.get("error.code"));
        assertEquals("messages", errorAttributes.get("error.param"));

    }

    @Test
    public void testCompletionGenericThrowable() {
        recordGenericThrowableTransaction();

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertEquals(true, summary.getAttributes().get("error"));
        assertEquals(1, summary.getAttributes().get("response.number_of_messages"));

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
        Event message = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator().next();
        assertEquals(false, message.getAttributes().get("is_response"));

        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttributes = errorEvent.getAttributes();
        assertEquals(0, errorAttributes.get("http.statusCode"));
        assertFalse("generic Throwable path never populates error.code", errorAttributes.containsKey("error.code"));
        assertFalse("generic Throwable path never populates error.param", errorAttributes.containsKey("error.param"));

    }

    @Test
    public void testCompletionWithCompleteUsageData() {
        recordLlmEvents(REQUEST_ID);

        for (Event messageEvent : introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE)) {
            assertEquals(0, messageEvent.getAttributes().get("token_count"));
        }

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        Map<String, Object> summaryAttributes = summary.getAttributes();
        assertEquals(10, summaryAttributes.get("response.usage.prompt_tokens"));
        assertEquals(5, summaryAttributes.get("response.usage.completion_tokens"));
        assertEquals(15, summaryAttributes.get("response.usage.total_tokens"));

    }

    @Test
    public void testCompletionWithIncompleteUsageData() {
        recordLlmEventsWithoutUsage();

        for (Event messageEvent : introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE)) {
            assertFalse(messageEvent.getAttributes().containsKey("token_count"));
        }

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        Map<String, Object> summaryAttributes = summary.getAttributes();
        assertFalse(summaryAttributes.containsKey("response.usage.prompt_tokens"));
        assertFalse(summaryAttributes.containsKey("response.usage.completion_tokens"));
        assertFalse(summaryAttributes.containsKey("response.usage.total_tokens"));
    }

    @Test
    public void testCompletionIncompleteUsageDataWithCallback() {
        LlmTokenCountCallback callback = (model, content) -> 100;
        LlmTokenCountCallbackHolder.setLlmTokenCountCallback(callback);

        recordLlmEventsWithoutUsage();

        for (Event messageEvent : introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE)) {
            assertEquals(100, messageEvent.getAttributes().get("token_count"));
        }

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        Map<String, Object> summaryAttributes = summary.getAttributes();
        assertFalse(summaryAttributes.containsKey("response.usage.prompt_tokens"));
        assertFalse(summaryAttributes.containsKey("response.usage.completion_tokens"));
        assertFalse(summaryAttributes.containsKey("response.usage.total_tokens"));
    }

    @Test
    public void testCompletionIncompleteUsageDataWithThrowingCallback() {
        LlmTokenCountCallback callback = (model, content) -> {
            throw new RuntimeException("token counting failed");
        };
        LlmTokenCountCallbackHolder.setLlmTokenCountCallback(callback);
        recordLlmEventsWithoutUsage();

        for (Event messageEvent : introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE)) {
            assertFalse("token_count should be omitted when the callback throws", messageEvent.getAttributes().containsKey("token_count"));
        }

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        Map<String, Object> summaryAttributes = summary.getAttributes();
        assertFalse(summaryAttributes.containsKey("response.usage.prompt_tokens"));
        assertFalse(summaryAttributes.containsKey("response.usage.completion_tokens"));
        assertFalse(summaryAttributes.containsKey("response.usage.total_tokens"));
    }

    @Test
    public void testRequestIdOmittedWhenEmpty() {
        recordLlmEvents("");

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertFalse(summary.getAttributes().containsKey("request_id"));

        Event message = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator().next();
        assertFalse(message.getAttributes().containsKey("request_id"));
    }

    @Test
    public void testEmptyChoices() {
        ChatCompletionCreateParams params = buildParams();
        ChatCompletion chatCompletion = buildChatCompletion(ChatCompletionServiceMock.ResponseVariant.EMPTY_CHOICES);

        ChatCompletionInvocation invocation = new ChatCompletionInvocation(
                Collections.emptyMap(), new HashMap<>(), params, chatCompletion, Headers.builder().build(), REQUEST_ID);
        invocation.recordLlmEvents(System.currentTimeMillis());

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        Map<String, Object> summaryAttrs = summary.getAttributes();
        Event message = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator().next();
        Map<String, Object> messageAttrs = message.getAttributes();

        assertEquals(1, summaryAttrs.get("response.number_of_messages"));
        assertEquals("user", messageAttrs.get("role"));
        assertFalse(summaryAttrs.containsKey("response.choices.finish_reason"));
    }

    @Test
    public void testNullChatCompletionResponse() {
        ChatCompletionCreateParams params = buildParams();

        ChatCompletionInvocation invocation = new ChatCompletionInvocation(
                Collections.emptyMap(), new HashMap<>(), params, null, Headers.builder().build(), REQUEST_ID);
        invocation.recordLlmEvents(System.currentTimeMillis());

        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        Map<String, Object> summaryAttrs = summary.getAttributes();

        assertFalse(summaryAttrs.containsKey("response.model"));
        assertFalse(summaryAttrs.containsKey("response.choices.finish_reason"));
        assertFalse(summaryAttrs.containsKey("error"));
        assertEquals(1, summaryAttrs.get("response.number_of_messages"));

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
    }

    @Trace(dispatcher = true, leaf = true)
    private Token captureTokenAsLeaf() {
        return NewRelic.getAgent().getTransaction().getToken();
    }

    @Trace(dispatcher = true)
    private Token captureActiveToken() {
        return NewRelic.getAgent().getTransaction().getToken();
    }

    @Trace(dispatcher = true)
    private void recordInTransaction() {
        ChatCompletionCreateParams params = buildParams();
        OpenAIServiceException exception = (OpenAIServiceException) ChatCompletionTestUtil.buildBadRequestException();

        ChatCompletionInvocation invocation =  new ChatCompletionInvocation(
                Collections.emptyMap(), new HashMap<>(), params, exception);
        invocation.recordLlmEvents(System.currentTimeMillis());
    }

    @Trace(dispatcher = true)
    private void recordGenericThrowableTransaction() {
        ChatCompletionCreateParams params = buildParams();
        Throwable throwable = new OpenAIIoException("Connection reset", null);

        ChatCompletionInvocation invocation = new ChatCompletionInvocation(
                Collections.emptyMap(), new HashMap<>(), params, throwable);

        invocation.recordLlmEvents(System.currentTimeMillis());
    }

    @Trace(dispatcher = true)
    private void recordLlmEvents(String requestId) {
        ChatCompletionCreateParams params = buildParams();
        ChatCompletion chatCompletion = buildChatCompletion();

        ChatCompletionInvocation invocation = new ChatCompletionInvocation(
                Collections.emptyMap(), new HashMap<>(), params, chatCompletion, Headers.builder().build(), requestId
        );
        invocation.recordLlmEvents(System.currentTimeMillis());
    }

    @Trace(dispatcher = true)
    private void recordLlmEventsWithoutUsage() {
        ChatCompletionCreateParams params = buildParams();
        ChatCompletion chatCompletion = buildChatCompletion(ChatCompletionServiceMock.ResponseVariant.NO_USAGE);

        ChatCompletionInvocation invocation = new ChatCompletionInvocation(
                Collections.emptyMap(), new HashMap<>(), params, chatCompletion, Headers.builder().build(), REQUEST_ID
        );
        invocation.recordLlmEvents(System.currentTimeMillis());
    }

    private ChatCompletionCreateParams buildParams() {
        return ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .build();
    }
}
