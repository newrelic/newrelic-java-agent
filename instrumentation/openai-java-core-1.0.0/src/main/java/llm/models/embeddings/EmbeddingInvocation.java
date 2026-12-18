/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.embeddings;

import com.newrelic.api.agent.Token;
import com.newrelic.agent.bridge.Transaction;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Segment;
import com.openai.core.http.Headers;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.EmbeddingCreateParams;
import llm.events.LlmEvent;
import llm.models.ModelInvocation;
import llm.models.ModelRequest;
import llm.models.ModelResponse;

import java.util.HashMap;
import java.util.Map;

import static llm.vendor.Vendor.OPENAI;

public class EmbeddingInvocation implements ModelInvocation {

    Map<String, String> linkingMetadata;
    Map<String, Object> userAttributes;
    ModelRequest modelRequest;
    ModelResponse modelResponse;

    public EmbeddingInvocation(Map<String, String> linkingMetadata, Map<String, Object> userAttributes,
            EmbeddingCreateParams embeddingCreateParams, CreateEmbeddingResponse createEmbeddingResponse, Headers responseHeaders, String httpRequestId) {
        this.linkingMetadata = linkingMetadata;
        this.userAttributes = userAttributes;
        this.modelRequest = new EmbeddingRequest(embeddingCreateParams);
        this.modelResponse = new EmbeddingResponse(createEmbeddingResponse, responseHeaders, httpRequestId);
    }

    public EmbeddingInvocation(Map<String, String> linkingMetadata, Map<String, Object> userAttributes, EmbeddingCreateParams embeddingCreateParams, OpenAIServiceException exception) {
        this.linkingMetadata = linkingMetadata;
        this.userAttributes = userAttributes;
        this.modelRequest = new EmbeddingRequest(embeddingCreateParams);
        this.modelResponse = new EmbeddingResponse(exception);
    }

    public EmbeddingInvocation(Map<String, String> linkingMetadata, Map<String, Object> userAttributes, EmbeddingCreateParams embeddingCreateParams, Throwable throwable) {
        this.linkingMetadata = linkingMetadata;
        this.userAttributes = userAttributes;
        this.modelRequest = new EmbeddingRequest(embeddingCreateParams);
        this.modelResponse = new EmbeddingResponse(throwable);
    }

    @Override
    public void setTracedMethodName(Transaction txn, String functionName) {
        txn.getTracedMethod().setMetricName("Llm", modelResponse.getOperationType(), OPENAI, functionName);
    }

    @Override
    public void setSegmentName(Segment segment, String functionName) {
        segment.setMetricName("Llm", modelResponse.getOperationType(), OPENAI, functionName);
    }

    @Override
    public void recordLlmEmbeddingEvent(long startTime, int index) {
        if (modelResponse.isErrorResponse()) {
            reportLlmError();
        }

        LlmEvent.Builder embeddingBuilder = new LlmEvent.Builder(this)
                .spanId()
                .traceId()
                .vendor()
                .ingestSource()
                .id(modelResponse.getLlmEmbeddingId())
                .requestId()
                .requestModel()
                .responseModel()
                .input(index)
                .responseHeaders()
                .error()
                .duration(System.currentTimeMillis() - startTime);

        if (embeddingHasUsage()) {
            embeddingBuilder
                    .responseUsagePromptTokens()
                    .responseUsageTotalTokens();
        }

        LlmEvent embeddingEvent = embeddingBuilder.build();
        embeddingEvent.recordLlmEmbeddingEvent();
    }

    @Override
    public void recordLlmChatCompletionSummaryEvent(long startTime, int numberOfMessages) {
        // no-op
    }

    @Override
    public void recordLlmChatCompletionMessageEvent(int sequence, String roleName, String message, boolean isResponse, boolean summaryHasFullUsage) {
        // no-op
    }

    @Override
    public void recordLlmEvents(long startTime) {
        int inputCount = getModelRequest().getNumberOfInputTextMessages();
        for (int i = 0; i < inputCount; i++) {
            recordLlmEmbeddingEvent(startTime, i);
        }
    }

    @Override
    public void recordLlmEventsAsync(long startTime, Token token) {
        if (token != null && token.isActive()) {
            token.linkAndExpire();
        }
        recordLlmEvents(startTime);
    }

    @Override
    public void reportLlmError() {
        Map<String, Object> errorParams = new HashMap<>();
        errorParams.put("http.statusCode", modelResponse.getStatusCode());
        String code = modelResponse.getErrorCode();

        if (code != null && !code.isEmpty()) {
            errorParams.put("error.code", code);
        }

        String param = modelResponse.getErrorParam();
        if (param != null && !param.isEmpty()) {
            errorParams.put("error.param", param);
        }

        String embeddingId = modelResponse.getLlmEmbeddingId();
        if (embeddingId != null && !embeddingId.isEmpty()) {
            errorParams.put("embedding_id", embeddingId);
        }

        NewRelic.noticeError("LlmError: " + modelResponse.getStatusText(), errorParams);
    }

    @Override
    public Map<String, String> getLinkingMetadata() {
        return this.linkingMetadata;
    }

    @Override
    public Map<String, Object> getUserAttributes() {
        return this.userAttributes;
    }

    @Override
    public ModelRequest getModelRequest() {
        return this.modelRequest;
    }

    @Override
    public ModelResponse getModelResponse() {
        return this.modelResponse;
    }

    private boolean embeddingHasUsage() {
        Integer prompt = modelResponse.getResponseUsagePromptTokens();
        Integer total = modelResponse.getResponseUsageTotalTokens();

        return prompt != null && total != null && prompt > 0 && total > 0;
    }
}
