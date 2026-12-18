/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models;

import com.newrelic.api.agent.NewRelic;
import com.openai.core.http.Headers;

import java.util.logging.Level;

public interface ModelResponse {
    // Operation types
    String COMPLETION = "completion";
    String EMBEDDING = "embedding";

    /**
     * Get the response message, potentially from a specific array index
     * if multiple messages are returned.
     *
     * @param index int indicating the index of a message in an array. May be ignored for response structures that always return a single message.
     * @return String representing the response message
     */
    String getResponseMessage(int index);

    /**
     * Get the number of response messages returned
     *
     * @return int representing the number of response messages returned
     */
    int getNumberOfResponseMessages();

    /**
     * Get the stop reason.
     *
     * @return String representing the stop reason
     */
    String getStopReason();

    /**
     * Get the operation type.
     *
     * @return String representing the operation type
     */
    String getOperationType();

    /**
     * Get the ID for the associated LlmChatCompletionSummary event.
     *
     * @return String representing the ID for the associated LlmChatCompletionSummary event
     */
    String getLlmChatCompletionSummaryId();

    /**
     * Get the ID for the associated LlmEmbedding event.
     *
     * @return String representing the ID for the associated LlmEmbedding event
     */
    String getLlmEmbeddingId();

    /**
     * Determine whether the response resulted in an error or not.
     *
     * @return boolean true when the LLM response is an error, false when the response was successful
     */
    boolean isErrorResponse();

    /**
     * Returns the error code.
     *
     * @return String representing the error code
     */
    String getErrorCode();

    /**
     * Returns the error param.
     *
     * @return String representing the error param
     */
    String getErrorParam();

    /**
     * Get the response status code.
     *
     * @return int representing the response status code
     */
    int getStatusCode();

    /**
     * Get the response status text.
     *
     * @return String representing the response status text
     */
    String getStatusText();

    /**
     * Get the response headers from the raw response
     *
     * @return Headers
     */
    Headers getResponseHeaders();

    /**
     * Get the HTTP request ID from the response headers, if available.
     *
     * @return String representing the request ID
     */
    String getHttpRequestId();

    /**
     * Get the response model from the LLM response metadata.
     *
     * @return String representing the response model
     */
    String getResponseModel();

    /**
     * Log when a parsing error occurs.
     *
     * @param e                Exception encountered when parsing the response
     * @param fieldBeingParsed field that was being parsed
     */
    static void logParsingFailure(Exception e, String fieldBeingParsed) {
        if (e != null) {
            NewRelic.getAgent().getLogger().log(Level.FINEST, e, "AIM: Error parsing " + fieldBeingParsed + " from ModelResponse");
        } else {
            NewRelic.getAgent().getLogger().log(Level.FINEST, "AIM: Unable to parse empty/null " + fieldBeingParsed + " from ModelResponse");
        }
    }

    /**
     * Get the number of tokens in the prompt/request from the LLM response usage metadata.
     *
     * @return Integer representing the prompt token count or null if not provided by the model
     */
    Integer getResponseUsagePromptTokens();

    /**
     * Get the number of tokens in the completion/response from the LLM response usage metadata.
     *
     * @return Integer representing the completion token count or null if not provided by the model
     */
    Integer getResponseUsageCompletionTokens();

    /**
     * Get the total number of tokens (prompt + completion) from the LLM response usage metadata.
     *
     * @return Integer representing the total token count or null if not provided by the model
     */
    Integer getResponseUsageTotalTokens();
}
