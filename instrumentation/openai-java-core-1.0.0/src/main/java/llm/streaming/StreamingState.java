/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.streaming;

import com.openai.core.http.Headers;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.completions.CompletionUsage;
import llm.models.ModelResponse;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static llm.models.ModelInvocation.getRandomGuid;

public class StreamingState implements ModelResponse {

    private Map<Long, StringBuilder> contentByIndex = new HashMap<>();
    private Map<Long, String> finishReasonByIndex = new HashMap<>();
    private final String llmChatCompletionSummaryId = getRandomGuid();
    private Headers  responseHeaders = null;
    private String httpRequestId = "";
    private String responseModel;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
    private boolean failureState;
    private String errorCode = "";
    private String errorParam = "";
    private String statusText = "";
    private int statusCode;


    @Override
    public String getResponseMessage(int index) {
        StringBuilder content = this.contentByIndex.get((long) index);
        return content != null ? content.toString() : "";
    }

    @Override
    public int getNumberOfResponseMessages() {
        HashSet<Long> totalIndices = new HashSet<>(this.contentByIndex.keySet());
        totalIndices.addAll(this.finishReasonByIndex.keySet());
        return totalIndices.size();
    }

    @Override
    public String getStopReason() {
        String reason = finishReasonByIndex.get(0L);
        return reason != null ? reason : "";
    }

    @Override
    public String getOperationType() {
        return COMPLETION;
    }

    @Override
    public String getLlmChatCompletionSummaryId() {
        return this.llmChatCompletionSummaryId;
    }

    @Override
    public String getLlmEmbeddingId() {
        return "";
    }

    @Override
    public boolean isErrorResponse() {
        return this.failureState;
    }

    @Override
    public String getErrorCode() {
        return this.errorCode;
    }

    @Override
    public String getErrorParam() {
        return this.errorParam;
    }

    @Override
    public int getStatusCode() {
        return this.statusCode;
    }

    @Override
    public String getStatusText() {
        return this.statusText;
    }

    @Override
    public Headers getResponseHeaders() {
        return this.responseHeaders;
    }

    @Override
    public String getHttpRequestId() {
        return this.httpRequestId;
    }

    @Override
    public String getResponseModel() {
        return this.responseModel;
    }

    @Override
    public Integer getResponseUsagePromptTokens() {
        return this.promptTokens;
    }

    @Override
    public Integer getResponseUsageCompletionTokens() {
        return this.completionTokens;
    }

    @Override
    public Integer getResponseUsageTotalTokens() {
        return this.totalTokens;
    }

    public void accumulateChunk(ChatCompletionChunk chunk) {
        if (chunk == null) return;

        this.responseModel = chunk.model();

        List<ChatCompletionChunk.Choice> choices = chunk.choices();

        if (choices.isEmpty()) {
            Optional<CompletionUsage> usageOpt = chunk.usage();
            if (usageOpt.isPresent()) {
                CompletionUsage usage = usageOpt.get();
                this.promptTokens = (int) usage.promptTokens();
                this.completionTokens = (int) usage.completionTokens();
                this.totalTokens = (int) usage.totalTokens();
            }
        } else {
            for (ChatCompletionChunk.Choice choice : choices) {
                long index = choice.index();
                ChatCompletionChunk.Choice.Delta delta = choice.delta();

                Optional<String> contentOpt = delta.content();
                if (contentOpt.isPresent()) {
                    String content = contentOpt.get();
                    this.contentByIndex.putIfAbsent(index, new StringBuilder());
                    this.contentByIndex.get(index).append(content);
                }

                Optional<ChatCompletionChunk.Choice.FinishReason> finishReasonOpt = choice.finishReason();
                if (finishReasonOpt.isPresent()) {
                    this.finishReasonByIndex.put(index, finishReasonOpt.get().asString());
                }
            }
        }
    }

    public void markStreamError(OpenAIServiceException exception) {
        this.failureState = true;
        this.errorCode = exception.code().orElse("");
        this.errorParam = exception.param().orElse("");
        this.statusCode = exception.statusCode();
        this.statusText = exception.getMessage() != null ? exception.getMessage() : "";
    }

    public void markStreamError(Throwable throwable) {
        this.failureState = true;
        this.statusCode = 0;

        if (throwable.getMessage() != null) {
            this.statusText = throwable.getMessage();
        } else {
            this.statusText = "";
        }
    }

    public void applyHttpResponse(Headers responseHeaders, String httpRequestId) {
        this.responseHeaders = responseHeaders;
        this.httpRequestId = httpRequestId;
    }
}
