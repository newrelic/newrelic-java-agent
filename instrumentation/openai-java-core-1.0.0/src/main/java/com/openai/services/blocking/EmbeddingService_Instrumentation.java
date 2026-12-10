/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.NoOpTransaction;
import com.newrelic.agent.bridge.Transaction;
import com.newrelic.api.agent.NewRelic;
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

import static com.newrelic.agent.bridge.aimonitoring.AiMonitoringUtils.isAiMonitoringEnabled;
import static llm.vendor.Vendor.VENDOR_VERSION;

@Weave(type = MatchType.Interface, originalName = "com.openai.services.blocking.EmbeddingService")
public abstract class EmbeddingService_Instrumentation {

    public CreateEmbeddingResponse create(EmbeddingCreateParams embeddingCreateParams) {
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

        CreateEmbeddingResponse embeddingResponse = null;
        Headers responseHeaders = null;
        String httpRequestId = "";
        EmbeddingInvocation embeddingInvocation = null;
        OpenAIServiceException serviceException = null;
        Throwable thrown = null;
        try (HttpResponseFor<CreateEmbeddingResponse> rawResponse = this.withRawResponse().create(embeddingCreateParams)) {
            embeddingResponse = rawResponse.parse();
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
                embeddingInvocation = new EmbeddingInvocation(linkingMetadata, userAttributes, embeddingCreateParams, serviceException);
            } else if (thrown != null) {
                embeddingInvocation = new EmbeddingInvocation(linkingMetadata, userAttributes, embeddingCreateParams, thrown);
            } else {
                embeddingInvocation = new EmbeddingInvocation(linkingMetadata, userAttributes, embeddingCreateParams, embeddingResponse, responseHeaders, httpRequestId);
            }

            if (txn != null && !(txn instanceof NoOpTransaction)) {
                embeddingInvocation.setTracedMethodName(txn, "create");
            }
            embeddingInvocation.recordLlmEvents(startTime);
        }
        return embeddingResponse;
    }

    public EmbeddingService.WithRawResponse withRawResponse() {
        return Weaver.callOriginal();
    }
}
