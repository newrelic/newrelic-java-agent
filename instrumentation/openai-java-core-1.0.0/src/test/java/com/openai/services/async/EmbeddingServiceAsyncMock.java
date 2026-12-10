/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.async;

import com.openai.core.ClientOptions;
import com.openai.core.RequestOptions;
import com.openai.core.http.HttpResponseFor;
import com.openai.errors.OpenAIException;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.EmbeddingCreateParams;
import com.openai.services.blocking.EmbeddingServiceMock;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Async twin of {@link EmbeddingServiceMock}. The async embeddings weave targets the single-arg
 * {@code create(params)} default method, which delegates to {@code withRawResponse().create(params)}, so
 * {@code WithRawResponse.create(...)} is the only method that must return real data.
 */
public class EmbeddingServiceAsyncMock implements EmbeddingServiceAsync {

    private final OpenAIException exceptionToThrow;

    public EmbeddingServiceAsyncMock() { this(null); }
    public EmbeddingServiceAsyncMock(OpenAIException exceptionToThrow) {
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
            public CompletableFuture<HttpResponseFor<CreateEmbeddingResponse>> create(@NotNull EmbeddingCreateParams params,
                    @NotNull RequestOptions requestOptions) {
                // Error path: complete the future exceptionally so the weave's whenComplete sees the Throwable.
                if (exceptionToThrow != null) {
                    CompletableFuture<HttpResponseFor<CreateEmbeddingResponse>> failed = new CompletableFuture<>();
                    failed.completeExceptionally(exceptionToThrow);
                    return failed;
                }
                // Success path: reuse the sync mock's HttpResponseFor fixture, wrapped in a completed future.
                HttpResponseFor<CreateEmbeddingResponse> raw = new EmbeddingServiceMock().withRawResponse()
                        .create(params, requestOptions);
                return CompletableFuture.completedFuture(raw);
            }
        };
    }

    @NotNull
    @Override
    public EmbeddingServiceAsync withOptions(@NotNull Consumer<ClientOptions.Builder> consumer) {
        return null;
    }

    @NotNull
    @Override
    public CompletableFuture<CreateEmbeddingResponse> create(@NotNull EmbeddingCreateParams params, @NotNull RequestOptions requestOptions) {
        return null;
    }
}