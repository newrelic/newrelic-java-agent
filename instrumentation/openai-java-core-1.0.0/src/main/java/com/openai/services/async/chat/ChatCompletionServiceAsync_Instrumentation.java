/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.async.chat;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.NoOpTransaction;
import com.newrelic.agent.bridge.Transaction;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Segment;
import com.newrelic.api.agent.Token;
import com.newrelic.api.agent.weaver.MatchType;
import com.newrelic.api.agent.weaver.Weave;
import com.newrelic.api.agent.weaver.Weaver;
import com.openai.core.http.AsyncStreamResponse;
import com.openai.core.http.Headers;
import com.openai.core.http.HttpResponseFor;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import llm.models.ModelInvocation;
import llm.models.ModelResponse;
import llm.models.chat.ChatCompletionInvocation;
import llm.streaming.TappedAsyncStreamResponse;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static com.newrelic.agent.bridge.aimonitoring.AiMonitoringUtils.isAiMonitoringEnabled;
import static com.newrelic.agent.bridge.aimonitoring.AiMonitoringUtils.isAiMonitoringStreamingEnabled;
import static llm.vendor.Vendor.OPENAI;
import static llm.vendor.Vendor.VENDOR_VERSION;

@Weave(type = MatchType.Interface, originalName = "com.openai.services.async.chat.ChatCompletionServiceAsync")
public class ChatCompletionServiceAsync_Instrumentation {
    public CompletableFuture<ChatCompletion> create(ChatCompletionCreateParams params) {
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

        CompletableFuture<HttpResponseFor<ChatCompletion>> rawFuture = this.withRawResponse().create(params);
        rawFuture.whenComplete(new BiConsumer<HttpResponseFor<ChatCompletion>, Throwable>() {
            @Override
            public void accept(HttpResponseFor<ChatCompletion> chatCompletionHttpResponseFor, Throwable throwable) {
                try {
                    ChatCompletionInvocation invocation;
                    if (throwable instanceof OpenAIServiceException) {
                        invocation = new ChatCompletionInvocation(linkingMetadata, userAttributes, params, (OpenAIServiceException) throwable);
                    } else if (throwable != null) {
                        invocation = new ChatCompletionInvocation(linkingMetadata, userAttributes, params, throwable);
                    } else {
                        ChatCompletion chatCompletion = chatCompletionHttpResponseFor.parse();
                        Headers responseHeaders = chatCompletionHttpResponseFor.headers();
                        String httpRequestId = chatCompletionHttpResponseFor.requestId().orElse("");
                        invocation = new ChatCompletionInvocation(linkingMetadata, userAttributes, params, chatCompletion, responseHeaders, httpRequestId);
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
        return rawFuture.thenApply(new Function<HttpResponseFor<ChatCompletion>, ChatCompletion>() {

            @Override
            public ChatCompletion apply(HttpResponseFor<ChatCompletion> chatCompletionHttpResponseFor) {
                return chatCompletionHttpResponseFor.parse();
            }
        });
    }

    public AsyncStreamResponse<ChatCompletionChunk> createStreaming(ChatCompletionCreateParams params) {
        long startTime = System.currentTimeMillis();
        AsyncStreamResponse<ChatCompletionChunk> realStream = Weaver.callOriginal();

        if (isAiMonitoringEnabled()) {
            Transaction txn = AgentBridge.getAgent().getTransaction(false);
            ModelInvocation.incrementInstrumentedSupportabilityMetric(VENDOR_VERSION);

            if (txn != null && !(txn instanceof NoOpTransaction)) {
                Segment segment = txn.startSegment("");
                ModelInvocation.setLlmTrueAgentAttribute(txn);
                segment.setMetricName("Llm", ModelResponse.COMPLETION, OPENAI, "createStreaming");

                if (isAiMonitoringStreamingEnabled()) {
                    Map<String, Object> userAttributes = txn.getUserAttributes();
                    Map<String, String> linkingMetadata = NewRelic.getAgent().getLinkingMetadata();
                    Token token = txn.getToken();

                    return new TappedAsyncStreamResponse(realStream, linkingMetadata, userAttributes, params, segment, token, startTime, Weaver.getImplementationTitle());
                } else {
                    segment.end();
                }
            }
        }
        return realStream;
    }

    public ChatCompletionServiceAsync.WithRawResponse withRawResponse() {
        return Weaver.callOriginal();
    }
}
