/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking;

import com.newrelic.agent.introspec.Event;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.Embedding;

import java.util.Collections;
import java.util.Map;

import static com.openai.services.blocking.EmbeddingServiceMock.RESPONSE_MODEL;
import static llm.events.LlmEvent.LLM_EMBEDDING;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EmbeddingTestUtil {
    public static void assertLlmEmbeddingAttributes(Event event, String requestModel, String responseModel, String input) {
        assertEquals(LLM_EMBEDDING, event.getType());
        Map<String, Object> attributes = event.getAttributes();

        // vendor/ingest variants
        assertEquals("openai", attributes.get("vendor"));
        assertEquals("Java", attributes.get("ingest_source"));

        // identifiers: id doubles as the embedding_id linkage and request_id from x-request-id header
        assertFalse(((String) attributes.get("id")).isEmpty());
        assertEquals(EmbeddingServiceMock.REQUEST_ID, attributes.get("request_id"));

        // request/response sourced independently, input comes from the request
        assertEquals(requestModel, attributes.get("request.model"));
        assertEquals(responseModel, attributes.get("response.model"));
        assertEquals(input, attributes.get("input"));

        assertTrue(((Float) attributes.get("duration")) >= 0);
        assertEquals(60, attributes.get("response.headers.ratelimitLimitRequests"));

        // OpenAI emits prompt/total tokens
        assertEquals(10, attributes.get("response.usage.prompt_tokens"));
        assertEquals(10, attributes.get("response.usage.total_tokens"));

        // embedding specific negative checks
        assertFalse("LlmEmbedding must not have response.usage.completion_tokens", attributes.containsKey("response.usage.completion_tokens"));
        assertFalse("LlmEmbedding must not have token_count", attributes.containsKey("token_count"));

        // llm.* positive and non-llm exclusions
        assertEquals("conversation-id-value", attributes.get("llm.conversation_id"));
        assertFalse(attributes.containsKey("test"));

        // no error
        assertFalse(attributes.containsKey("error"));
    }

    public static CreateEmbeddingResponse buildCreateEmbeddingResponse() {
        return buildCreateEmbeddingResponse(EmbeddingServiceMock.ResponseVariant.FULL);
    }

    public static CreateEmbeddingResponse buildCreateEmbeddingResponse(EmbeddingServiceMock.ResponseVariant variant) {
        Embedding embedding = Embedding.builder()
                .embedding(Collections.singletonList(0.1f))
                .index(0L)
                .build();

        long tokens = variant == EmbeddingServiceMock.ResponseVariant.NO_USAGE ? 0L :10L;
        CreateEmbeddingResponse.Usage usage = CreateEmbeddingResponse.Usage.builder()
                .promptTokens(tokens)
                .totalTokens(tokens)
                .build();

        return CreateEmbeddingResponse.builder()
                .addData(embedding)
                .model(RESPONSE_MODEL)
                .usage(usage)
                .build();
    }
}
