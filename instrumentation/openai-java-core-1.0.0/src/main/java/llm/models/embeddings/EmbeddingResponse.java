/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.embeddings;

import com.openai.core.http.Headers;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import llm.models.ModelResponse;

import static llm.models.ModelInvocation.getRandomGuid;

public class EmbeddingResponse implements ModelResponse {

    private final String responseModel;
    private final int responseUsagePromptTokens;
    private final int responseUsageTotalTokens;
    private final String llmEmbeddingId;
    private final String operationType;
    private final boolean errorResponse;
    private final String errorCode;
    private final String errorParam;
    private final int statusCode;
    private final String statusText;
    private final Headers responseHeaders;
    private final String httpRequestId;

    public EmbeddingResponse(CreateEmbeddingResponse embeddingResponse, Headers responseHeaders, String httpRequestId) {
        if (embeddingResponse == null) {
            ModelResponse.logParsingFailure(null, "EmbeddingResponse is null");
            this.responseModel = "";
            this.responseUsagePromptTokens = 0;
            this.responseUsageTotalTokens = 0;
            this.llmEmbeddingId = getRandomGuid();
            this.operationType = EMBEDDING;
            this.errorResponse = false;
            this.errorCode = "";
            this.errorParam = "";
            this.statusCode = 0;
            this.statusText = "";
            this.responseHeaders = responseHeaders;
            this.httpRequestId = httpRequestId;
            return;
        }

        this.responseModel = extractResponseModel(embeddingResponse);
        this.responseUsagePromptTokens = extractPromptTokens(embeddingResponse);
        this.responseUsageTotalTokens = extractTotalTokens(embeddingResponse);
        this.llmEmbeddingId = getRandomGuid();
        this.operationType = EMBEDDING;
        this.errorResponse = false;
        this.errorCode = "";
        this.errorParam = "";
        this.statusCode = 0;
        this.statusText = "";
        this.responseHeaders = responseHeaders;
        this.httpRequestId = httpRequestId;
    }

    public EmbeddingResponse(OpenAIServiceException exception) {
        this.operationType = EMBEDDING;
        this.llmEmbeddingId = getRandomGuid();
        this.errorResponse = true;
        this.errorCode = exception.code().orElse("");
        this.errorParam = exception.param().orElse("");
        this.statusCode = exception.statusCode();
        this.statusText = exception.getMessage();
        this.responseUsagePromptTokens = 0;
        this.responseUsageTotalTokens = 0;
        this.responseHeaders = null;
        this.httpRequestId = "";
        this.responseModel = "";
    }

    public EmbeddingResponse(Throwable throwable) {
        this.operationType = EMBEDDING;
        this.llmEmbeddingId = getRandomGuid();
        this.errorResponse = true;
        this.errorCode = "";
        this.errorParam = "";
        this.statusCode = 0;
        this.statusText = throwable.getMessage() != null ? throwable.getMessage() : "";
        this.responseUsagePromptTokens = 0;
        this.responseUsageTotalTokens = 0;
        this.responseHeaders = null;
        this.httpRequestId = "";
        this.responseModel = "";
    }

    @Override
    public String getResponseMessage(int index) {
        return "";
    }

    @Override
    public int getNumberOfResponseMessages() {
        return 0;
    }

    @Override
    public String getStopReason() {
        return "";
    }

    @Override
    public String getOperationType() {
        return  this.operationType;
    }

    @Override
    public String getLlmChatCompletionSummaryId() {
        return "";
    }

    @Override
    public String getLlmEmbeddingId() {
        return this.llmEmbeddingId;
    }

    @Override
    public boolean isErrorResponse() {
        return this.errorResponse;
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
        return responseUsagePromptTokens;
    }

    @Override
    public Integer getResponseUsageCompletionTokens() {
        // Embeddings produce vectors, not text — there is no completion-token count.
        // Returning null ensures the completion_tokens attribute is never emitted on LlmEmbedding.
        return null;
    }

    @Override
    public Integer getResponseUsageTotalTokens() {
        return responseUsageTotalTokens;
    }

    private String extractResponseModel(CreateEmbeddingResponse embeddingResponse) {
        try {
            return embeddingResponse.model();
        } catch (Exception e) {
            ModelResponse.logParsingFailure(e, "model");
            return "";
        }
    }

    private int extractPromptTokens(CreateEmbeddingResponse embeddingResponse) {
        try {
            return (int) embeddingResponse.usage().promptTokens();
        } catch (Exception e) {
            ModelResponse.logParsingFailure(e, "usage.promptTokens");
        }
        return 0;
    }

    private int extractTotalTokens(CreateEmbeddingResponse embeddingResponse) {
        try {
            return (int) embeddingResponse.usage().totalTokens();
        } catch (Exception e) {
            ModelResponse.logParsingFailure(e, "usage.totalTokens");
        }
        return 0;
    }
}
