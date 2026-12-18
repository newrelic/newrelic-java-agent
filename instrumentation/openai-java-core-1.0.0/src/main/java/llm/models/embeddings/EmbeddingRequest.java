/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.embeddings;

import com.openai.models.embeddings.EmbeddingCreateParams;
import llm.models.ModelRequest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static llm.models.ModelRequest.logParsingFailure;

public class EmbeddingRequest implements ModelRequest {

    private final String modelId;
    private final List<String> inputs;

    public EmbeddingRequest(EmbeddingCreateParams embeddingCreateParams) {
        if  (embeddingCreateParams == null) {
            logParsingFailure(null, "EmbeddingCreateParams is null");
            this.modelId = "";
            this.inputs = Collections.emptyList();
            return;
        }

        this.modelId = extractModelId(embeddingCreateParams);
        this.inputs = extractInputs(embeddingCreateParams);
    }

    @Override
    public int getMaxTokensToSample() {
        return 0;
    }

    @Override
    public float getTemperature() {
        return 0f;
    }

    @Override
    public String getRequestMessage(int index) {
        return "";
    }

    @Override
    public String getRequestRole(int index) {
        return "";
    }

    @Override
    public int getNumberOfRequestMessages() {
        return 0;
    }

    @Override
    public String getInputText(int index) {
        if (index < 0 || index >= inputs.size()) return "";
        return this.inputs.get(index);
    }

    @Override
    public int getNumberOfInputTextMessages() {
        return this.inputs.size();
    }

    @Override
    public String getModelId() {
        return this.modelId;
    }

    private static List<String> extractInputs(EmbeddingCreateParams params) {
        try {
            EmbeddingCreateParams.Input input = params.input();
            if (input.isString()) {
                return Collections.singletonList(input.asString());
            } else if (input.isArrayOfStrings()) {
                return new ArrayList<>(input.asArrayOfStrings());
            }
            logParsingFailure(null, "embedding input is tokenized (non-text) and will not be recorded");
            return Collections.emptyList();
        } catch (Exception e) {
            logParsingFailure(e, "input");
            return Collections.emptyList();
        }
    }

    private static String extractModelId(EmbeddingCreateParams params) {
        try {
            String extractedModelId = params.model().asString();
            if (extractedModelId.isEmpty()) {
                logParsingFailure(null, "modelId is empty");
            }
            return extractedModelId;
        } catch (Exception e) {
            logParsingFailure(e, "modelId");
            return "";
        }
    }
}
