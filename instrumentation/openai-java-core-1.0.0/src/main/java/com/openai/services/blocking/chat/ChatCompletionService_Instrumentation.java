/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking.chat;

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
import com.openai.core.http.StreamResponse;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import llm.models.ModelInvocation;
import llm.models.ModelResponse;
import llm.models.chat.ChatCompletionInvocation;
import llm.streaming.TappedStreamResponse;

import java.util.HashMap;
import java.util.Map;

import static com.newrelic.agent.bridge.aimonitoring.AiMonitoringUtils.isAiMonitoringEnabled;
import static com.newrelic.agent.bridge.aimonitoring.AiMonitoringUtils.isAiMonitoringStreamingEnabled;
import static llm.vendor.Vendor.OPENAI;
import static llm.vendor.Vendor.VENDOR_VERSION;

@Weave(type = MatchType.Interface, originalName = "com.openai.services.blocking.chat.ChatCompletionService")
public abstract class ChatCompletionService_Instrumentation {

    public ChatCompletion create(ChatCompletionCreateParams params) {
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

        ChatCompletion chatCompletion = null;
        Headers responseHeaders = null;
        String httpRequestId = "";
        ChatCompletionInvocation invocation = null;
        OpenAIServiceException serviceException = null;
        Throwable thrown = null;
        try (HttpResponseFor<ChatCompletion> rawResponse = this.withRawResponse().create(params)) {
            chatCompletion = rawResponse.parse();
            responseHeaders = rawResponse.headers();
            httpRequestId = rawResponse.requestId().orElse("");
        } catch (OpenAIServiceException e) {
            serviceException = e;
            throw e;
        } catch (Throwable t) {
            thrown = t;
            throw t;
        } finally {
            if (serviceException != null) {
                invocation = new ChatCompletionInvocation(linkingMetadata, userAttributes, params, serviceException);
            } else if (thrown != null) {
                invocation = new ChatCompletionInvocation(linkingMetadata, userAttributes, params, thrown);
            } else {
                invocation = new ChatCompletionInvocation(linkingMetadata, userAttributes, params, chatCompletion, responseHeaders, httpRequestId);
            }

            if (txn != null && !(txn instanceof NoOpTransaction)) {
                invocation.setTracedMethodName(txn, "create");
            }
            invocation.recordLlmEvents(startTime);
        }
        return chatCompletion;
    }

    public StreamResponse<ChatCompletionChunk> createStreaming(ChatCompletionCreateParams params) {
        long startTime = System.currentTimeMillis();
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

                    StreamResponse<ChatCompletionChunk> realStream = null;
                    Headers responseHeaders = null;
                    String httpRequestId = "";
                    OpenAIServiceException serviceException = null;
                    Throwable thrown = null;

                    try {
                        HttpResponseFor<StreamResponse<ChatCompletionChunk>> rawResponse = this.withRawResponse().createStreaming(params);
                        realStream = rawResponse.parse();
                        responseHeaders = rawResponse.headers();
                        httpRequestId = rawResponse.requestId().orElse("");
                    } catch (OpenAIServiceException e) {
                        serviceException = e;
                        throw e;
                    } catch (Throwable t) {
                        thrown = t;
                        throw t;
                    } finally {
                        if (serviceException != null || thrown != null) {
                            ChatCompletionInvocation chatCompletionInvocation = serviceException != null
                                    ? new ChatCompletionInvocation(linkingMetadata, userAttributes, params, serviceException)
                                    : new ChatCompletionInvocation(linkingMetadata, userAttributes, params, thrown);
                            chatCompletionInvocation.recordLlmEvents(startTime);
                            segment.end();
                        }
                    }

                    Token token = txn.getToken();
                    return new TappedStreamResponse(realStream, linkingMetadata, userAttributes, params, segment, token, startTime, Weaver.getImplementationTitle(), responseHeaders, httpRequestId);
                } else {
                    segment.end();
                }
            }
        }
        return Weaver.callOriginal();
    }

    public ChatCompletionService.WithRawResponse withRawResponse() {
        return Weaver.callOriginal();
    }
}
