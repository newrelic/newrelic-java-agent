/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.chat;

import com.newrelic.api.agent.Token;
import com.newrelic.agent.bridge.Transaction;
import com.newrelic.agent.bridge.aimonitoring.LlmTokenCountCallbackHolder;
import com.newrelic.api.agent.LlmTokenCountCallback;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Segment;
import com.openai.core.http.Headers;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import llm.events.LlmEvent;
import llm.models.ModelInvocation;
import llm.models.ModelRequest;
import llm.models.ModelResponse;
import llm.streaming.StreamingState;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

import static llm.vendor.Vendor.OPENAI;

public class ChatCompletionInvocation implements ModelInvocation {

    Map<String, String> linkingMetadata;
    Map<String, Object> userAttributes;
    ModelRequest modelRequest;
    ModelResponse modelResponse;

    public ChatCompletionInvocation(Map<String, String> linkingMetadata, Map<String, Object> userAttributes,
                                    ChatCompletionCreateParams params, ChatCompletion chatCompletion, Headers responseHeaders, String httpRequestId) {
        this.linkingMetadata = linkingMetadata;
        this.userAttributes = userAttributes;
        this.modelRequest = new ChatCompletionRequest(params);
        this.modelResponse = new ChatCompletionResponse(chatCompletion, responseHeaders, httpRequestId);
    }

    public ChatCompletionInvocation(Map<String, String> linkingMetadata, Map<String, Object> userAttributes, ChatCompletionCreateParams params, OpenAIServiceException exception) {
        this.linkingMetadata = linkingMetadata;
        this.userAttributes = userAttributes;
        this.modelRequest = new ChatCompletionRequest(params);
        this.modelResponse = new ChatCompletionResponse(exception);
    }

    public ChatCompletionInvocation(Map<String, String> linkingMetadata, Map<String, Object> userAttributes, ChatCompletionCreateParams params, Throwable throwable) {
        this.linkingMetadata = linkingMetadata;
        this.userAttributes = userAttributes;
        this.modelRequest = new ChatCompletionRequest(params);
        this.modelResponse = new ChatCompletionResponse(throwable);
    }

    public ChatCompletionInvocation(Map<String, String> linkingMetadata, Map<String, Object> userAttributes, ChatCompletionCreateParams params, StreamingState streamingState) {
        this.linkingMetadata = linkingMetadata;
        this.userAttributes = userAttributes;
        this.modelRequest = new ChatCompletionRequest(params);
        this.modelResponse = streamingState;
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

    }

    @Override
    public void recordLlmChatCompletionSummaryEvent(long startTime, int numberOfMessages) {
        recordLlmChatCompletionSummaryEvent(startTime, numberOfMessages, null);
    }

    public void recordLlmChatCompletionSummaryEvent(long startTime, int numberOfMessages, Integer timeToFirstToken) {
        if (modelResponse.isErrorResponse()) {
            reportLlmError();
        }

        LlmEvent.Builder summaryBuilder = new LlmEvent.Builder(this)
                .spanId()
                .traceId()
                .vendor()
                .ingestSource()
                .id(modelResponse.getLlmChatCompletionSummaryId())
                .requestId()
                .requestModel()
                .responseModel()
                .requestTemperature()
                .requestMaxTokens()
                .responseNumberOfMessages(numberOfMessages)
                .responseChoicesFinishReason()
                .responseHeaders()
                .error()
                .duration(System.currentTimeMillis() - startTime);

        if (timeToFirstToken != null) {
            summaryBuilder.timeToFirstToken(timeToFirstToken);
        }

        if (summaryHasFullUsage()) {
            summaryBuilder
                    .responseUsagePromptTokens()
                    .responseUsageCompletionTokens()
                    .responseUsageTotalTokens();
        }

        LlmEvent summaryEvent = summaryBuilder.build();
        summaryEvent.recordLlmChatCompletionSummaryEvent();

    }

    @Override
    public void recordLlmChatCompletionMessageEvent(int sequence, String roleName, String message, boolean isResponse, boolean summaryHasFullUsage) {
        Integer tokenCount = resolveTokenCount(summaryHasFullUsage, message);

        LlmEvent.Builder messageBuilder = new LlmEvent.Builder(this)
                .spanId()
                .traceId()
                .vendor()
                .ingestSource()
                .id(ModelInvocation.getRandomGuid())
                .requestId()
                .completionId()
                .sequence(sequence)
                .role(roleName)
                .content(message)
                .isResponse(isResponse);

        if (tokenCount != null) {
            messageBuilder.tokenCount(tokenCount);
        }

        LlmEvent event = messageBuilder.build();
        event.recordLlmChatCompletionMessageEvent();
    }

    @Override
    public void recordLlmEvents(long startTime) {
        recordLlmEvents(startTime, null);
    }

    public void recordLlmEvents(long startTime, Integer timeToFirstToken) {
        int requestCount = modelRequest.getNumberOfRequestMessages();
        int responseCount = modelResponse.getNumberOfResponseMessages();
        int total = requestCount + responseCount;
        boolean summaryHasFullUsage = summaryHasFullUsage();

        recordLlmChatCompletionSummaryEvent(startTime, total, timeToFirstToken);

        int sequence = 0;
        for (int i = 0; i < requestCount; i++) {
            recordLlmChatCompletionMessageEvent(sequence++,
                    modelRequest.getRequestRole(i),
                    modelRequest.getRequestMessage(i),
                    false,
                    summaryHasFullUsage);
        }

        for (int i = 0; i < responseCount; i++) {
            recordLlmChatCompletionMessageEvent(sequence++,
                    "assistant", // OpenAI response messages are always "assistant"
                    modelResponse.getResponseMessage(i),
                    true,
                    summaryHasFullUsage);
        }
    }

    @Override
    public void recordLlmEventsAsync(long startTime, Token token) {
        recordLlmEventsAsync(startTime, token, null);
    }

    public void recordLlmEventsAsync(long startTime, Token token, Integer timeToFirstToken) {
        if (token != null && token.isActive()) {
            token.linkAndExpire();
        }
        recordLlmEvents(startTime, timeToFirstToken);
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

        String summaryId = modelResponse.getLlmChatCompletionSummaryId();
        if (summaryId != null && !summaryId.isEmpty()) {
            errorParams.put("completion_id", summaryId);
        }

        NewRelic.noticeError("LlmError: " + modelResponse.getStatusText(), errorParams);
    }

    @Override
    public Map<String, String> getLinkingMetadata() {
        return linkingMetadata;
    }

    @Override
    public Map<String, Object> getUserAttributes() {
        return userAttributes;
    }

    @Override
    public ModelRequest getModelRequest() {
        return modelRequest;
    }

    @Override
    public ModelResponse getModelResponse() {
        return modelResponse;
    }

    private Integer resolveTokenCount(boolean summaryHasFullUsage, String content) {
        if (summaryHasFullUsage) {
            return 0;
        }
        LlmTokenCountCallback callback = LlmTokenCountCallbackHolder.getLlmTokenCountCallback();
        if (callback == null) {
            return null;
        }
        try {
            return callback.calculateLlmTokenCount(modelRequest.getModelId(), content);
        } catch (Exception e) {
            NewRelic.getAgent().getLogger().log(Level.FINEST, e, "AIM: User-provided LlmTokenCountCallback threw an exception calculating token count" +
                    " for model {0}; omitting token_count attribute. Check the callback implementation.", modelRequest.getModelId());
            return null;
        }
    }

    private boolean summaryHasFullUsage() {
        Integer prompt = modelResponse.getResponseUsagePromptTokens();
        Integer completion = modelResponse.getResponseUsageCompletionTokens();
        Integer total = modelResponse.getResponseUsageTotalTokens();

        return prompt != null && completion != null && total != null && prompt > 0 && completion > 0 && total > 0;
    }
}
