/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking.chat;

import com.newrelic.agent.introspec.Event;
import com.openai.core.JsonValue;
import com.openai.core.http.Headers;
import com.openai.errors.BadRequestException;
import com.openai.errors.OpenAIException;
import com.openai.models.ErrorObject;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionMessage;
import com.openai.models.completions.CompletionUsage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static com.openai.services.blocking.chat.ChatCompletionServiceMock.RESPONSE_CONTENT;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.RESPONSE_MODEL;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_SUMMARY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChatCompletionTestUtil {

    /**
     * Assert the attributes of an LlmChatCompletionSummary event recorded for the happy-path,
     * full-usage sync chat-completion flow (the {@link ChatCompletionServiceMock} fixture).
     *
     * @param event         the LlmChatCompletionSummary custom event
     * @param requestModel  expected request.model (the model requested via ChatCompletionCreateParams)
     * @param responseModel expected response.model (the served model on the ChatCompletion) — pass a
     *                      value distinct from requestModel to guard the request/response sourcing split
     * @param finishReason  expected response.choices.finish_reason
     */
    public static void assertLlmChatCompletionSummaryAttributes(Event event, String requestModel, String responseModel, String finishReason) {
        assertLlmChatCompletionSummaryAttributes(event, requestModel, responseModel, finishReason, null);
    }

    public static void assertLlmChatCompletionSummaryAttributes(Event event, String requestModel, String responseModel, String finishReason, Boolean expectTimeToFirstToken) {
        assertEquals(LLM_CHAT_COMPLETION_SUMMARY, event.getType());

        Map<String, Object> attributes = event.getAttributes();

        // Vendor
        assertEquals("openai", attributes.get("vendor"));
        assertEquals("Java", attributes.get("ingest_source"));

        // Identifiers
        assertFalse(((String) attributes.get("id")).isEmpty());
        assertEquals(ChatCompletionServiceMock.REQUEST_ID, attributes.get("request_id"));

        assertEquals(requestModel, attributes.get("request.model"));
        assertEquals(responseModel, attributes.get("response.model"));
        assertFalse(attributes.containsKey("test"));
        assertEquals(finishReason, attributes.get("response.choices.finish_reason"));
        assertEquals(2, attributes.get("response.number_of_messages"));
        assertTrue(((Float) attributes.get("duration")) >= 0);
        assertEquals(0.7f, attributes.get("request.temperature"));
        assertEquals(100, attributes.get("request.max_tokens"));
        assertEquals(10, attributes.get("response.usage.prompt_tokens"));
        assertEquals(5, attributes.get("response.usage.completion_tokens"));
        assertEquals(15, attributes.get("response.usage.total_tokens"));
        assertEquals(60, attributes.get("response.headers.ratelimitLimitRequests"));
        assertEquals("conversation-id-value", attributes.get("llm.conversation_id"));
        assertFalse(attributes.containsKey("error"));

        if (expectTimeToFirstToken != null) {
            if (expectTimeToFirstToken) {
                assertTrue(((Integer) attributes.get("time_to_first_token")) >= 0);
            } else {
                assertFalse(attributes.containsKey("time_to_first_token"));
            }
        }
    }

    public static void assertLlmChatCompletionMessageAttributes(Event message, String content, String role, int sequence, boolean isResponse) {
        Map<String, Object> attributes = message.getAttributes();

        // Vendor
        assertEquals("openai", attributes.get("vendor"));
        assertEquals("Java", attributes.get("ingest_source"));

        // Identifiers
        assertFalse(((String) attributes.get("id")).isEmpty());
        assertFalse(((String) attributes.get("completion_id")).isEmpty());
        assertEquals(ChatCompletionServiceMock.REQUEST_ID, attributes.get("request_id"));

        assertEquals(role, attributes.get("role"));
        assertEquals(content, attributes.get("content"));
        assertEquals(sequence, attributes.get("sequence"));
        assertEquals(isResponse, attributes.get("is_response"));
        assertEquals(0, attributes.get("token_count"));
        assertEquals("conversation-id-value", attributes.get("llm.conversation_id"));
        assertFalse(attributes.containsKey("error"));
    }

    public static void assertAsyncStreamingChatCompletionMessageAttributes(Event message, String content, String role, int sequence, boolean isResponse) {
        Map<String, Object> attributes = message.getAttributes();

        assertFalse(attributes.containsKey("request_id"));
        assertEquals("openai", attributes.get("vendor"));
        assertEquals("Java", attributes.get("ingest_source"));
        assertFalse(((String) attributes.get("id")).isEmpty());
        assertFalse(((String) attributes.get("completion_id")).isEmpty());
        assertEquals(role, attributes.get("role"));
        assertEquals(content, attributes.get("content"));
        assertEquals(sequence, attributes.get("sequence"));
        assertEquals(isResponse, attributes.get("is_response"));
        assertEquals(0, attributes.get("token_count"));
        assertEquals("conversation-id-value", attributes.get("llm.conversation_id"));
        assertFalse(attributes.containsKey("error"));
    }

    public static OpenAIException buildBadRequestException() {
        ErrorObject errorObject = ErrorObject.builder()
                .code("invalid_api_key")
                .message("Invalid Request")
                .param("messages")
                .type("invalid_request_error")
                .build();

        return BadRequestException.builder()
                .headers(Headers.builder().build())
                .error(errorObject)
                .build();
    }

    public static List<ChatCompletionChunk> chatCompletionChunkEventsNoUsage() {
        return contentChunks();
    }

    public static List<ChatCompletionChunk> chatCompletionChunkEvents() {
        List<ChatCompletionChunk> chunks = new ArrayList<>();
        chunks.add(buildChunk(ChatCompletionChunk.Choice.Delta.builder().build(), null));
        chunks.add(buildChunk(ChatCompletionChunk.Choice.Delta.builder().content("The sky").build(), null));
        chunks.add(buildChunk(ChatCompletionChunk.Choice.Delta.builder().content(" is blue.").build(), null));
        chunks.add(buildChunk(ChatCompletionChunk.Choice.Delta.builder().build(),
                ChatCompletionChunk.Choice.FinishReason.STOP));
        chunks.add(ChatCompletionChunk.builder()
                .id("chatcmpl-stream-abc123")
                .created(1700000000L)
                .model(RESPONSE_MODEL)
                .choices(Collections.emptyList())
                .usage(CompletionUsage.builder()
                        .promptTokens(10L)
                        .completionTokens(5L)
                        .totalTokens(15L)
                        .build())
                .build());
        return chunks;
    }


    public static List<ChatCompletionChunk> chatCompletionChunkEventsMultiChoice() {
        List<ChatCompletionChunk> chunks = new ArrayList<>();
        chunks.add(buildChunk(0L, ChatCompletionChunk.Choice.Delta.builder().content("Choice A").build(), null));
        chunks.add(buildChunk(1L, ChatCompletionChunk.Choice.Delta.builder().content("Choice B").build(), null));
        chunks.add(buildChunk(0L, ChatCompletionChunk.Choice.Delta.builder().build(), ChatCompletionChunk.Choice.FinishReason.STOP));
        chunks.add(buildChunk(1L, ChatCompletionChunk.Choice.Delta.builder().build(), ChatCompletionChunk.Choice.FinishReason.STOP));
        chunks.add(ChatCompletionChunk.builder()
                .id("chatcmpl-stream-abc123")
                .created(1700000000L)
                .model(RESPONSE_MODEL)
                .choices(Collections.emptyList())
                .usage(CompletionUsage.builder()
                        .promptTokens(10L)
                        .completionTokens(5L)
                        .totalTokens(15L)
                        .build())
                .build());
        return chunks;
    }


    private static List<ChatCompletionChunk> contentChunks() {
        List<ChatCompletionChunk> chunks = new ArrayList<>();
        chunks.add(buildChunk(ChatCompletionChunk.Choice.Delta.builder().content("The sky").build(), null));
        chunks.add(buildChunk(ChatCompletionChunk.Choice.Delta.builder().content(" is blue.").build(), null));
        chunks.add(buildChunk(ChatCompletionChunk.Choice.Delta.builder().build(), ChatCompletionChunk.Choice.FinishReason.STOP));
        return chunks;
    }

    private static ChatCompletionChunk buildChunk(ChatCompletionChunk.Choice.Delta delta, ChatCompletionChunk.Choice.FinishReason finishReason) {
        return buildChunk(0L, delta, finishReason);
    }

    private static ChatCompletionChunk buildChunk(long index, ChatCompletionChunk.Choice.Delta delta, ChatCompletionChunk.Choice.FinishReason finishReason) {
        ChatCompletionChunk.Choice choice = ChatCompletionChunk.Choice.builder()
                .index(index)
                .delta(delta)
                .finishReason(finishReason)
                .build();
        return ChatCompletionChunk.builder()
                .id("chatcmpl-stream-abc123")
                .created(1700000000L)
                .model(RESPONSE_MODEL)
                .choices(Collections.singletonList(choice))
                .build();
    }

    public static ChatCompletion buildChatCompletion() {
        return buildChatCompletion(ChatCompletionServiceMock.ResponseVariant.FULL);
    }

    public static ChatCompletion buildChatCompletion(ChatCompletionServiceMock.ResponseVariant variant) {
        ChatCompletionMessage chatCompletionMessage = ChatCompletionMessage.builder()
                .role(JsonValue.from("assistant"))
                .content(RESPONSE_CONTENT)
                .refusal((String) null)
                .build();

        ChatCompletion.Choice chatCompletionChoice = ChatCompletion.Choice.builder()
                .finishReason(ChatCompletion.Choice.FinishReason.STOP)
                .index(0L)
                .message(chatCompletionMessage)
                .logprobs((ChatCompletion.Choice.Logprobs) null)
                .build();

        List<ChatCompletion.Choice> choices = variant ==ChatCompletionServiceMock.ResponseVariant.EMPTY_CHOICES
                ? Collections.<ChatCompletion.Choice>emptyList()
                : Collections.singletonList(chatCompletionChoice);

        ChatCompletion.Builder builder = ChatCompletion.builder()
                .id("chatCompletion-abc123")
                .created(1700000000L)
                .model(RESPONSE_MODEL)
                .choices(choices);

        if (variant != ChatCompletionServiceMock.ResponseVariant.NO_USAGE) {
            CompletionUsage completionUsage = CompletionUsage.builder()
                    .promptTokens(10L)
                    .completionTokens(5L)
                    .totalTokens(15L)
                    .build();
            builder.usage(completionUsage);
        }
        return builder.build();
    }

}