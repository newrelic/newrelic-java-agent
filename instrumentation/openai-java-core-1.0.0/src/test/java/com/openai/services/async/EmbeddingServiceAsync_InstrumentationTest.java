/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.async;

import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Trace;
import com.openai.errors.OpenAIException;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.EmbeddingCreateParams;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static com.openai.services.blocking.EmbeddingServiceMock.INPUT;
import static com.openai.services.blocking.EmbeddingServiceMock.MODEL;
import static com.openai.services.blocking.EmbeddingServiceMock.RESPONSE_MODEL;
import static com.openai.services.blocking.EmbeddingTestUtil.assertLlmEmbeddingAttributes;
import static com.openai.services.blocking.chat.ChatCompletionTestUtil.buildBadRequestException;
import static llm.events.LlmEvent.LLM_EMBEDDING;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.async"}, configName = "llm_enabled.yml")
public class EmbeddingServiceAsync_InstrumentationTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void before() {
        introspector.clear();
    }

    @Test
    public void testCreateEmbeddingAsync() throws Exception {

        createEmbeddingInTransactionAsync().get();

        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(5));
        String txnName = "OtherTransaction/Custom/com.openai.services.async.EmbeddingServiceAsync_InstrumentationTest/createEmbeddingInTransactionAsync";
        assertEquals(1, introspector.getTransactionEvents(txnName).size());

        assertTrue(introspector.getMetricsForTransaction(txnName).containsKey("Llm/embedding/OpenAI/create"));
        assertTrue(introspector.getUnscopedMetrics().containsKey("Supportability/Java/ML/OpenAI/1.0.0"));
        assertEquals(1, introspector.getCustomEvents(LLM_EMBEDDING).size());
    }

    @Test
    public void testEmbeddingAsyncAttributes() throws Exception {

        createEmbeddingAttributesCheckAsync().get();
        Event embedding = introspector.getCustomEvents(LLM_EMBEDDING).iterator().next();
        assertLlmEmbeddingAttributes(embedding, MODEL, RESPONSE_MODEL, INPUT);
    }

    @Test
    public void testEmbeddingAsyncServiceException() throws Exception {

        try {
            createEmbeddingInTransactionAsyncWithException(buildBadRequestException()).get();
            fail("weave should rethrow");
        } catch (ExecutionException | InterruptedException expected) {}

        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(5));

        Event errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttributes = errorEvent.getAttributes();
        assertEquals(400, errorAttributes.get("http.statusCode"));
        assertEquals("invalid_api_key", errorAttributes.get("error.code"));
        assertEquals("messages",  errorAttributes.get("error.param"));
        assertFalse(((String) errorAttributes.get("embedding_id")).isEmpty());
    }

    @Trace(dispatcher = true)
    private CompletableFuture<CreateEmbeddingResponse> createEmbeddingInTransactionAsync() {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        EmbeddingCreateParams params = buildParams();
        return new EmbeddingServiceAsyncMock().create(params);
    }

    @Trace(dispatcher = true)
    private CompletableFuture<CreateEmbeddingResponse> createEmbeddingAttributesCheckAsync() {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        EmbeddingCreateParams params = buildParams();
        return new EmbeddingServiceAsyncMock().create(params);
    }

    @Trace(dispatcher = true)
    private CompletableFuture<CreateEmbeddingResponse> createEmbeddingInTransactionAsyncWithException(OpenAIException exception) {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        EmbeddingCreateParams params = buildParams();
        return new EmbeddingServiceAsyncMock(exception).create(params);
    }

    private EmbeddingCreateParams buildParams() {
        return EmbeddingCreateParams.builder()
                .model(MODEL)
                .input(INPUT)
                .build();
    }

}