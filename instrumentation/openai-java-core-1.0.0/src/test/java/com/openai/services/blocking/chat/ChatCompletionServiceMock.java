/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking.chat;

import com.openai.core.ClientOptions;
import com.openai.core.RequestOptions;
import com.openai.core.http.Headers;
import com.openai.core.http.HttpResponseFor;
import com.openai.core.http.StreamResponse;
import com.openai.errors.OpenAIException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionDeleteParams;
import com.openai.models.chat.completions.ChatCompletionDeleted;
import com.openai.models.chat.completions.ChatCompletionListPage;
import com.openai.models.chat.completions.ChatCompletionListParams;
import com.openai.models.chat.completions.ChatCompletionRetrieveParams;
import com.openai.models.chat.completions.ChatCompletionUpdateParams;
import com.openai.services.blocking.chat.completions.MessageService;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.function.Consumer;

import static com.openai.services.blocking.chat.ChatCompletionTestUtil.buildChatCompletion;

public class ChatCompletionServiceMock implements ChatCompletionService {

    public static final String MODEL = "gpt-4o-mini";
    public static final String RESPONSE_MODEL = "gpt-4o-mini-2026";
    public static final String REQUEST_CONTENT = "What is the color of the sky?";
    public static final String RESPONSE_CONTENT = "The sky is blue.";
    public static final String FINISH_REASON = "stop";
    public static final String REQUEST_ID = "req_abc123";

    /** Selects which {@link ChatCompletion} fixture the mock parses to. */
    public enum ResponseVariant {
        FULL,
        NO_USAGE,
        EMPTY_CHOICES,
        NULL_RESPONSE,
        MULTI_CHOICE
    }

    private final OpenAIException exceptionToThrow;
    private final ResponseVariant responseVariant;

    public ChatCompletionServiceMock() { this(null, ResponseVariant.FULL); }
    public ChatCompletionServiceMock(OpenAIException exceptionToThrow) { this(exceptionToThrow, ResponseVariant.FULL); }
    public ChatCompletionServiceMock(ResponseVariant responseVariant) { this(null, responseVariant); }
    public ChatCompletionServiceMock(OpenAIException exceptionToThrow, ResponseVariant responseVariant) {
        this.exceptionToThrow = exceptionToThrow;
        this.responseVariant = responseVariant;
    }

    @NotNull
    @Override
    public WithRawResponse withRawResponse() {
        return new WithRawResponse() {

            @NotNull
            @Override
            public WithRawResponse withOptions(@NotNull Consumer<ClientOptions.Builder> consumer) {
                return null;
            }

            @NotNull
            @Override
            public MessageService.WithRawResponse messages() {
                return null;
            }

            @NotNull
            @Override
            public HttpResponseFor<ChatCompletion> create(@NotNull ChatCompletionCreateParams chatCompletionCreateParams,
                    @NotNull RequestOptions requestOptions) {
                if (exceptionToThrow != null) {
                    throw exceptionToThrow;
                }

                return new HttpResponseFor<ChatCompletion>() {
                    @Override
                    public void close() { }

                    @NotNull
                    @Override
                    public InputStream body() {
                        return new ByteArrayInputStream(new byte[0]);
                    }

                    @NotNull
                    @Override
                    public Headers headers() {
                        return buildHeaders();
                    }

                    @Override
                    public int statusCode() {
                        return 200;
                    }

                    @Override
                    public ChatCompletion parse() {
                        return responseVariant == ResponseVariant.NULL_RESPONSE ? null : buildChatCompletion(responseVariant);
                    }
                };
            }

            @NotNull
            @Override
            public HttpResponseFor<StreamResponse<ChatCompletionChunk>> createStreaming(@NotNull ChatCompletionCreateParams chatCompletionCreateParams,
                    @NotNull RequestOptions requestOptions) {
                if (exceptionToThrow != null) {
                    throw exceptionToThrow;
                }

                return new HttpResponseFor<StreamResponse<ChatCompletionChunk>>() {
                    @Override
                    public void close() {

                    }

                    @NotNull
                    @Override
                    public InputStream body() {
                        return new ByteArrayInputStream(new byte[0]);
                    }

                    @NotNull
                    @Override
                    public Headers headers() {
                        return buildHeaders();
                    }

                    @Override
                    public int statusCode() {
                        return 200;
                    }

                    @Override
                    public StreamResponse<ChatCompletionChunk> parse() {
                        if (responseVariant == ResponseVariant.NO_USAGE) {
                            return new StreamResponseMock(ChatCompletionTestUtil.chatCompletionChunkEventsNoUsage());
                        } else if (responseVariant == ResponseVariant.MULTI_CHOICE) {
                            return new StreamResponseMock(ChatCompletionTestUtil.chatCompletionChunkEventsMultiChoice());
                        }
                        return new StreamResponseMock(ChatCompletionTestUtil.chatCompletionChunkEvents());
                    }
                };
            }

            @NotNull
            @Override
            public HttpResponseFor<ChatCompletion> retrieve(@NotNull ChatCompletionRetrieveParams chatCompletionRetrieveParams,
                    @NotNull RequestOptions requestOptions) {
                return null;
            }

            @NotNull
            @Override
            public HttpResponseFor<ChatCompletion> update(@NotNull ChatCompletionUpdateParams chatCompletionUpdateParams,
                    @NotNull RequestOptions requestOptions) {
                return null;
            }

            @NotNull
            @Override
            public HttpResponseFor<ChatCompletionListPage> list(@NotNull ChatCompletionListParams chatCompletionListParams,
                    @NotNull RequestOptions requestOptions) {
                return null;
            }

            @NotNull
            @Override
            public HttpResponseFor<ChatCompletionDeleted> delete(@NotNull ChatCompletionDeleteParams chatCompletionDeleteParams,
                    @NotNull RequestOptions requestOptions) {
                return null;
            }
        };
    }

    @NotNull
    @Override
    public ChatCompletionService withOptions(@NotNull Consumer<ClientOptions.Builder> consumer) {
        return null;
    }

    @NotNull
    @Override
    public MessageService messages() {
        return null;
    }

    @NotNull
    @Override
    public ChatCompletion create(@NotNull ChatCompletionCreateParams chatCompletionCreateParams, @NotNull RequestOptions requestOptions) {
        return null;
    }

    @NotNull
    @Override
    public StreamResponse<ChatCompletionChunk> createStreaming(@NotNull ChatCompletionCreateParams chatCompletionCreateParams,
            @NotNull RequestOptions requestOptions) {
        return null;
    }

    @NotNull
    @Override
    public ChatCompletion retrieve(@NotNull ChatCompletionRetrieveParams chatCompletionRetrieveParams, @NotNull RequestOptions requestOptions) {
        return null;
    }

    @NotNull
    @Override
    public ChatCompletion update(@NotNull ChatCompletionUpdateParams chatCompletionUpdateParams, @NotNull RequestOptions requestOptions) {
        return null;
    }

    @NotNull
    @Override
    public ChatCompletionListPage list(@NotNull ChatCompletionListParams chatCompletionListParams, @NotNull RequestOptions requestOptions) {
        return null;
    }

    @NotNull
    @Override
    public ChatCompletionDeleted delete(@NotNull ChatCompletionDeleteParams chatCompletionDeleteParams, @NotNull RequestOptions requestOptions) {
        return null;
    }

    private static Headers buildHeaders() {
        return Headers.builder()
                .put("x-request-id", REQUEST_ID)
                .put("x-ratelimit-limit-requests", "60")
                .build();
    }

}
