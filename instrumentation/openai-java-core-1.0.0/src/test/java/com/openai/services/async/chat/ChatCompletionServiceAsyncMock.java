/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.async.chat;

import com.openai.core.ClientOptions;
import com.openai.core.RequestOptions;
import com.openai.core.http.AsyncStreamResponse;
import com.openai.core.http.HttpResponseFor;
import com.openai.core.http.StreamResponse;
import com.openai.errors.OpenAIException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionDeleteParams;
import com.openai.models.chat.completions.ChatCompletionDeleted;
import com.openai.models.chat.completions.ChatCompletionListPageAsync;
import com.openai.models.chat.completions.ChatCompletionListParams;
import com.openai.models.chat.completions.ChatCompletionRetrieveParams;
import com.openai.models.chat.completions.ChatCompletionUpdateParams;
import com.openai.services.async.chat.completions.MessageServiceAsync;
import com.openai.services.blocking.chat.ChatCompletionServiceMock;
import com.openai.services.blocking.chat.ChatCompletionTestUtil;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Async twin of {@link ChatCompletionServiceMock}. The async chat weave targets the single-arg
 * {@code create(params)} (a Kotlin default method that delegates to {@code withRawResponse().create(params)}),
 * so the only method that must return real data is {@code WithRawResponse.create(...)}. Every other abstract
 * interface method is a null stub, exactly as in the sync mock.
 */
public class ChatCompletionServiceAsyncMock implements ChatCompletionServiceAsync {

    private final OpenAIException exceptionToThrow;

    public ChatCompletionServiceAsyncMock() { this(null); }
    public ChatCompletionServiceAsyncMock(OpenAIException exceptionToThrow) {
        this.exceptionToThrow = exceptionToThrow;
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
            public MessageServiceAsync.WithRawResponse messages() {
                return null;
            }

            @NotNull
            @Override
            public CompletableFuture<HttpResponseFor<ChatCompletion>> create(@NotNull ChatCompletionCreateParams params,
                    @NotNull RequestOptions requestOptions) {
                // Error path: complete the future exceptionally so the weave's whenComplete sees the
                // Throwable (the real SDK returns a failed future, not a synchronous throw).
                if (exceptionToThrow != null) {
                    CompletableFuture<HttpResponseFor<ChatCompletion>> failed = new CompletableFuture<>();
                    failed.completeExceptionally(exceptionToThrow);
                    return failed;
                }
                // Success path: reuse the sync mock's HttpResponseFor fixture, wrapped in a completed future.
                HttpResponseFor<ChatCompletion> raw = new ChatCompletionServiceMock().withRawResponse()
                        .create(params, requestOptions);
                return CompletableFuture.completedFuture(raw);
            }

            @NotNull
            @Override
            public CompletableFuture<HttpResponseFor<StreamResponse<ChatCompletionChunk>>> createStreaming(
                    @NotNull ChatCompletionCreateParams params, @NotNull RequestOptions requestOptions) {
                return null;
            }

            @NotNull
            @Override
            public CompletableFuture<HttpResponseFor<ChatCompletion>> retrieve(@NotNull ChatCompletionRetrieveParams params,
                    @NotNull RequestOptions requestOptions) {
                return null;
            }

            @NotNull
            @Override
            public CompletableFuture<HttpResponseFor<ChatCompletion>> update(@NotNull ChatCompletionUpdateParams params,
                    @NotNull RequestOptions requestOptions) {
                return null;
            }

            @NotNull
            @Override
            public CompletableFuture<HttpResponseFor<ChatCompletionListPageAsync>> list(@NotNull ChatCompletionListParams params,
                    @NotNull RequestOptions requestOptions) {
                return null;
            }

            @NotNull
            @Override
            public CompletableFuture<HttpResponseFor<ChatCompletionDeleted>> delete(@NotNull ChatCompletionDeleteParams params,
                    @NotNull RequestOptions requestOptions) {
                return null;
            }
        };
    }

    @NotNull
    @Override
    public ChatCompletionServiceAsync withOptions(@NotNull Consumer<ClientOptions.Builder> consumer) {
        return null;
    }

    @NotNull
    @Override
    public MessageServiceAsync messages() {
        return null;
    }

    @NotNull
    @Override
    public CompletableFuture<ChatCompletion> create(@NotNull ChatCompletionCreateParams params, @NotNull RequestOptions requestOptions) {
        return null;
    }

    @NotNull
    @Override
    public AsyncStreamResponse<ChatCompletionChunk> createStreaming(@NotNull ChatCompletionCreateParams params,
            @NotNull RequestOptions requestOptions) {
        return new AsyncStreamResponseMock(ChatCompletionTestUtil.chatCompletionChunkEvents());
    }

    @NotNull
    @Override
    public CompletableFuture<ChatCompletion> retrieve(@NotNull ChatCompletionRetrieveParams params, @NotNull RequestOptions requestOptions) {
        return null;
    }

    @NotNull
    @Override
    public CompletableFuture<ChatCompletion> update(@NotNull ChatCompletionUpdateParams params, @NotNull RequestOptions requestOptions) {
        return null;
    }

    @NotNull
    @Override
    public CompletableFuture<ChatCompletionListPageAsync> list(@NotNull ChatCompletionListParams params, @NotNull RequestOptions requestOptions) {
        return null;
    }

    @NotNull
    @Override
    public CompletableFuture<ChatCompletionDeleted> delete(@NotNull ChatCompletionDeleteParams params, @NotNull RequestOptions requestOptions) {
        return null;
    }
}