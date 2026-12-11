/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking;

import com.openai.core.ClientOptions;
import com.openai.core.RequestOptions;
import com.openai.core.http.Headers;
import com.openai.core.http.HttpResponseFor;
import com.openai.errors.OpenAIException;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.EmbeddingCreateParams;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.function.Consumer;

import static com.openai.services.blocking.EmbeddingTestUtil.buildCreateEmbeddingResponse;

public class EmbeddingServiceMock implements EmbeddingService {

    public static final String MODEL = "gpt-4o-mini";
    public static final String RESPONSE_MODEL = "gpt-4o-mini-2026";
    public static final String INPUT = "What is the color of the sky?";
    public static final String REQUEST_ID = "req_abc123";

    public enum ResponseVariant {
        FULL,
        NO_USAGE,
        NULL_RESPONSE
    }

    private final OpenAIException exceptionToThrow;
    private final ResponseVariant responseVariant;

    public EmbeddingServiceMock() { this(null, ResponseVariant.FULL); }
    public EmbeddingServiceMock(OpenAIException exceptionToThrow) { this(exceptionToThrow, ResponseVariant.FULL); }
    public EmbeddingServiceMock(ResponseVariant responseVariant) { this(null, responseVariant); }
    public EmbeddingServiceMock(OpenAIException exceptionToThrow, ResponseVariant responseVariant) {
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
            public HttpResponseFor<CreateEmbeddingResponse> create(@NotNull EmbeddingCreateParams embeddingCreateParams,
                    @NotNull RequestOptions requestOptions) {
                if (exceptionToThrow != null) {
                    throw exceptionToThrow;
                }

                return new HttpResponseFor<CreateEmbeddingResponse>() {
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
                    public CreateEmbeddingResponse parse() {
                        return responseVariant == ResponseVariant.NULL_RESPONSE ? null : buildCreateEmbeddingResponse(responseVariant);
                    }
                };
            }
        };
    }

    @NotNull
    @Override
    public EmbeddingService withOptions(@NotNull Consumer<ClientOptions.Builder> consumer) {
        return null;
    }

    @NotNull
    @Override
    public CreateEmbeddingResponse create(@NotNull EmbeddingCreateParams embeddingCreateParams, @NotNull RequestOptions requestOptions) {
        if (exceptionToThrow != null) {
            throw exceptionToThrow;
        }
        return null;
    }

    @NotNull
    @Override
    public CreateEmbeddingResponse create(@NotNull EmbeddingCreateParams embeddingCreateParams) {
        return null;
    }

    private static Headers buildHeaders() {
        return Headers.builder()
                .put("x-request-id", REQUEST_ID)
                .put("x-ratelimit-limit-requests", "60")
                .build();
    }
}
