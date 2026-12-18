/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.async;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.NoOpTransaction;
import com.newrelic.agent.bridge.Transaction;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Segment;
import com.newrelic.api.agent.Token;
import com.newrelic.api.agent.weaver.MatchType;
import com.newrelic.api.agent.weaver.Weave;
import com.newrelic.api.agent.weaver.Weaver;
import com.openai.core.http.Headers;
import com.openai.core.http.HttpResponseFor;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.EmbeddingCreateParams;
import llm.models.ModelInvocation;
import llm.models.embeddings.EmbeddingInvocation;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static com.newrelic.agent.bridge.aimonitoring.AiMonitoringUtils.isAiMonitoringEnabled;
import static llm.vendor.Vendor.VENDOR_VERSION;

@Weave(type = MatchType.Interface, originalName = "com.openai.services.async.EmbeddingServiceAsync")
public class EmbeddingServiceAsync_Instrumentation {

    public CompletableFuture<CreateEmbeddingResponse> create(EmbeddingCreateParams params) {
        if (!isAiMonitoringEnabled()) {
            return Weaver.callOriginal();
        }

        long startTime = System.currentTimeMillis();
        Transaction txn = AgentBridge.getAgent().getTransaction(false);
        Map<String, String> linkingMetadata = NewRelic.getAgent().getLinkingMetadata();
        Map<String, Object> userAttributes = (txn != null && !(txn instanceof NoOpTransaction))
                ? txn.getUserAttributes()
                : new HashMap<>();

        ModelInvocation.incrementInstrumentedSupportabilityMetric(VENDOR_VERSION);
        if (txn != null && !(txn instanceof NoOpTransaction)) {
            ModelInvocation.setLlmTrueAgentAttribute(txn);
        }

        final Segment segment = txn != null && !(txn instanceof NoOpTransaction) ? txn.startSegment("") : null;
        final Token token = txn != null && !(txn instanceof NoOpTransaction) ? txn.getToken() : null;

        CompletableFuture<HttpResponseFor<CreateEmbeddingResponse>> rawFuture = this.withRawResponse().create(params);
        rawFuture.whenComplete(new BiConsumer<HttpResponseFor<CreateEmbeddingResponse>, Throwable>() {
            @Override
            public void accept(HttpResponseFor<CreateEmbeddingResponse> embeddingHttpResponseFor, Throwable throwable) {
                try {
                    EmbeddingInvocation invocation;
                    if (throwable instanceof OpenAIServiceException) {
                        invocation = new EmbeddingInvocation(linkingMetadata, userAttributes, params, (OpenAIServiceException) throwable);
                    } else if (throwable != null) {
                        invocation = new EmbeddingInvocation(linkingMetadata, userAttributes, params, throwable);
                    } else {
                        CreateEmbeddingResponse embeddingResponse = embeddingHttpResponseFor.parse();
                        Headers responseHeaders = embeddingHttpResponseFor.headers();
                        String httpRequestId = embeddingHttpResponseFor.requestId().orElse("");
                        invocation = new EmbeddingInvocation(linkingMetadata, userAttributes, params, embeddingResponse, responseHeaders, httpRequestId);
                    }

                    if (segment != null) {
                        invocation.setSegmentName(segment, "create");
                    }
                    invocation.recordLlmEventsAsync(startTime, token);
                } catch (Throwable t) {
                    AgentBridge.instrumentation.noticeInstrumentationError(t, Weaver.getImplementationTitle());
                } finally {
                    if (segment != null) {
                        segment.endAsync();
                    }
                }
            }
        });
        return rawFuture.thenApply(new Function<HttpResponseFor<CreateEmbeddingResponse>, CreateEmbeddingResponse>() {

            @Override
            public CreateEmbeddingResponse apply(HttpResponseFor<CreateEmbeddingResponse> embeddingHttpResponseFor) {
                return embeddingHttpResponseFor.parse();
            }
        });
    }

    public EmbeddingServiceAsync.WithRawResponse withRawResponse() {
        return Weaver.callOriginal();
    }
}
