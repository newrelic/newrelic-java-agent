/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.chat;

import com.openai.core.http.Headers;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionMessage;
import com.openai.models.completions.CompletionUsage;
import llm.models.ModelResponse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static llm.models.ModelInvocation.getRandomGuid;
import static llm.models.ModelResponse.logParsingFailure;

public class ChatCompletionResponse implements ModelResponse {

    private final List<String> responseMessages;
    private final int numberOfResponseMessages;
    private final String stopReason;
    private final String operationType;
    private final String llmChatCompletionSummaryId;
    private final String llmEmbeddingId;
    private final boolean errorResponse;
    private final String errorCode;
    private final String errorParam;
    private final int statusCode;
    private final String statusText;
    private final int responseUsagePromptTokens;
    private final int responseUsageCompletionTokens;
    private final int responseUsageTotalTokens;
    private final Headers responseHeaders;
    private final String httpRequestId;
    private final String responseModel;

    public ChatCompletionResponse(ChatCompletion chatCompletionObj, Headers responseHeaders, String httpRequestId) {
        if (chatCompletionObj == null) {
            logParsingFailure(null, "ChatCompletion is null");
            this.responseMessages = Collections.emptyList();
            this.numberOfResponseMessages = 0;
            this.stopReason = "";
            this.operationType = COMPLETION;
            this.llmChatCompletionSummaryId = getRandomGuid();
            this.llmEmbeddingId = "";
            this.errorResponse = false;
            this.errorCode = "";
            this.errorParam = "";
            this.statusCode = 0;
            this.statusText = "";
            this.responseUsagePromptTokens = 0;
            this.responseUsageCompletionTokens = 0;
            this.responseUsageTotalTokens = 0;
            this.responseHeaders = null;
            this.httpRequestId = "";
            this.responseModel = "";
            return;
        }

        this.responseMessages = extractResponseMessages(chatCompletionObj);
        this.numberOfResponseMessages = responseMessages.size();
        this.stopReason = extractStopReason(chatCompletionObj);
        this.operationType = COMPLETION;
        this.llmChatCompletionSummaryId = getRandomGuid();
        this.llmEmbeddingId = "";
        this.errorResponse = false;
        this.errorCode = "";
        this.errorParam = "";
        this.statusCode = 0;
        this.statusText = "";
        this.responseUsagePromptTokens = extractResponseUsagePromptTokens(chatCompletionObj);
        this.responseUsageCompletionTokens = extractResponseUsageCompletionTokens(chatCompletionObj);
        this.responseUsageTotalTokens = extractResponseUsageTotalTokens(chatCompletionObj);
        this.responseHeaders = responseHeaders;
        this.httpRequestId = httpRequestId;
        this.responseModel = extractResponseModel(chatCompletionObj);
    }

    public ChatCompletionResponse(OpenAIServiceException exception) {
        this.responseMessages = Collections.emptyList();
        this.numberOfResponseMessages = 0;
        this.stopReason = "";
        this.operationType = COMPLETION;
        this.llmChatCompletionSummaryId = getRandomGuid();
        this.llmEmbeddingId = "";
        this.errorResponse = true;
        this.errorCode = exception.code().orElse("");
        this.errorParam = exception.param().orElse("");
        this.statusCode = exception.statusCode();
        this.statusText = exception.getMessage();
        this.responseUsagePromptTokens = 0;
        this.responseUsageCompletionTokens = 0;
        this.responseUsageTotalTokens = 0;
        this.responseHeaders = null;
        this.httpRequestId = "";
        this.responseModel = "";
    }

    public ChatCompletionResponse(Throwable throwable) {
        this.responseMessages = Collections.emptyList();
        this.numberOfResponseMessages = 0;
        this.stopReason = "";
        this.operationType = COMPLETION;
        this.llmChatCompletionSummaryId = getRandomGuid();
        this.llmEmbeddingId = "";
        this.errorResponse = true;
        this.errorCode = "";
        this.errorParam = "";
        this.statusCode = 0;
        this.statusText = throwable.getMessage() != null ? throwable.getMessage() : "";
        this.responseUsagePromptTokens = 0;
        this.responseUsageCompletionTokens = 0;
        this.responseUsageTotalTokens = 0;
        this.responseHeaders = null;
        this.httpRequestId = "";
        this.responseModel = "";
    }

    @Override
    public String getResponseMessage(int index) {
        if (index < 0 || index >= responseMessages.size()) {
            return "";
        }
        return responseMessages.get(index);
    }

    @Override
    public int getNumberOfResponseMessages() {
        return numberOfResponseMessages;
    }

    @Override
    public String getStopReason() {
        return stopReason;
    }

    @Override
    public String getOperationType() {
        return operationType;
    }

    @Override
    public String getLlmChatCompletionSummaryId() {
        return llmChatCompletionSummaryId;
    }

    @Override
    public String getLlmEmbeddingId() {
        return llmEmbeddingId;
    }

    @Override
    public boolean isErrorResponse() {
        return errorResponse;
    }

    @Override
    public String getErrorCode() { return errorCode; }

    @Override
    public String getErrorParam() { return errorParam; }

    @Override
    public int getStatusCode() {
        return statusCode;
    }

    @Override
    public String getStatusText() {
        return statusText;
    }

    @Override
    public Headers getResponseHeaders() { return responseHeaders; }

    @Override
    public String getHttpRequestId() { return httpRequestId; }

    @Override
    public String getResponseModel() {
        return responseModel;
    }

    @Override
    public Integer getResponseUsagePromptTokens() {
        return responseUsagePromptTokens;
    }

    @Override
    public Integer getResponseUsageCompletionTokens() {
        return responseUsageCompletionTokens;
    }

    @Override
    public Integer getResponseUsageTotalTokens() {
        return responseUsageTotalTokens;
    }

    private static List<String> extractResponseMessages(ChatCompletion chatCompletionObj) {
        try {
            List<ChatCompletion.Choice> choices = chatCompletionObj.choices();
            if (choices.isEmpty()) {
                logParsingFailure(null, "choices is empty");
                return Collections.emptyList();
            }
            List<String> extractedMessages = new ArrayList<>();
            for (ChatCompletion.Choice choice : choices) {
                extractedMessages.add(extractContent(choice));
            }
            return extractedMessages;
        } catch (Exception e) {
            logParsingFailure(e, "choices");
            return Collections.emptyList();
        }
    }

    private static String extractContent(ChatCompletion.Choice choice) {
        if (choice == null) {
            return "";
        }
        try {
            ChatCompletionMessage message = choice.message();
            Optional<String> content = message.content();
            return content.orElse("");
        } catch (Exception e) {
            logParsingFailure(e, "choice message content");
            return "";
        }
    }

    private static String extractStopReason(ChatCompletion chatCompletionObj) {
        try {
            List<ChatCompletion.Choice> choices = chatCompletionObj.choices();
            if (choices.isEmpty()) {
                return "";
            }
            return choices.get(0).finishReason().asString();
        } catch (Exception e) {
            logParsingFailure(e, "finishReason");
            return "";
        }
    }

    private static int extractResponseUsagePromptTokens(ChatCompletion chatCompletionObj) {
        try {
            Optional<CompletionUsage> usage = chatCompletionObj.usage();
            return usage.isPresent() ? (int) usage.get().promptTokens() : 0;
        } catch (Exception e) {
            logParsingFailure(e, "usage.promptTokens");
            return 0;
        }
    }

    private static int extractResponseUsageCompletionTokens(ChatCompletion chatCompletionObj) {
        try {
            Optional<CompletionUsage> usage = chatCompletionObj.usage();
            return usage.isPresent() ? (int) usage.get().completionTokens() : 0;
        } catch (Exception e) {
            logParsingFailure(e, "usage.completionTokens");
            return 0;
        }
    }

    private static int extractResponseUsageTotalTokens(ChatCompletion chatCompletionObj) {
        try {
            Optional<CompletionUsage> usage = chatCompletionObj.usage();
            return usage.isPresent() ? (int) usage.get().totalTokens() : 0;
        } catch (Exception e) {
            logParsingFailure(e, "usage.totalTokens");
            return 0;
        }
    }

    private static String extractResponseModel(ChatCompletion chatCompletionObj) {
        try {
            return chatCompletionObj.model();
        } catch (Exception e) {
            logParsingFailure(e, "model");
            return "";
        }
    }
}