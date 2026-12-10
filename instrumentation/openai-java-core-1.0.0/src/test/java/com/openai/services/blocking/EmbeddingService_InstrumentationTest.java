/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking;

import com.newrelic.agent.introspec.ErrorEvent;
import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Trace;
import com.openai.core.http.Headers;
import com.openai.errors.BadRequestException;
import com.openai.errors.OpenAIException;
import com.openai.errors.OpenAIIoException;
import com.openai.models.ErrorObject;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.EmbeddingCreateParams;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import static com.openai.services.blocking.EmbeddingServiceMock.INPUT;
import static com.openai.services.blocking.EmbeddingServiceMock.MODEL;
import static com.openai.services.blocking.EmbeddingServiceMock.RESPONSE_MODEL;
import static llm.events.LlmEvent.LLM_EMBEDDING;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking"}, configName = "llm_enabled.yml")
public class EmbeddingService_InstrumentationTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void before() {
        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(2));
        introspector.clear();
    }

    @Test
    public void testCreateEmbedding() {
        CreateEmbeddingResponse result = createInTransaction();

        assertNotNull(result);
        introspector.getFinishedTransactionCount(TimeUnit.SECONDS.toMillis(2));

        String txnName = "OtherTransaction/Custom/com.openai.services.blocking.EmbeddingService_InstrumentationTest/createInTransaction";
        assertEquals(1, introspector.getTransactionEvents(txnName).size());
        assertTrue(introspector.getMetricsForTransaction(txnName).containsKey("Llm/embedding/OpenAI/create"));
        assertTrue(introspector.getUnscopedMetrics().containsKey("Supportability/Java/ML/OpenAI/1.0.0"));
        assertEquals(1, introspector.getCustomEvents(LLM_EMBEDDING).size());

        Event embedding = introspector.getCustomEvents(LLM_EMBEDDING).iterator().next();
        EmbeddingTestUtil.assertLlmEmbeddingAttributes(embedding, MODEL, RESPONSE_MODEL, INPUT);
    }

    @Test
    public void testEmbeddingServiceException() {
        try {
            createInTransaction(buildBadRequestException());
            fail("weave should rethrow");
        } catch (OpenAIException expected) { }

        // embeddings emit no summary event, so the linkage key on the error is embedding_id (not completion_id)
        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttributes = errorEvent.getAttributes();
        assertEquals(400, errorAttributes.get("http.statusCode"));
        assertEquals("invalid_api_key", errorAttributes.get("error.code"));
        assertEquals("messages", errorAttributes.get("error.param"));
        assertFalse(((String) errorAttributes.get("embedding_id")).isEmpty());
    }

    static OpenAIException buildBadRequestException() {
        ErrorObject errorObject = ErrorObject.builder()
                .code("invalid_api_key")
                .message("Invalid Request")
                .param("messages")
                .type("invalid_request_error")
                .build();

        return BadRequestException.builder()
                .headers(Headers.builder().build())
                .error(errorObject)
                .build();
    }

    @Test
    public void testEmbeddingIOException() {
        try {
            createInTransaction(new OpenAIIoException("Connection reset", null));
            fail("weave should rethrow");
        } catch (OpenAIException expected) {}

        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttributes = errorEvent.getAttributes();
        assertEquals(0, errorAttributes.get("http.statusCode"));
        assertFalse(errorAttributes.containsKey("error.code"));
        assertFalse(errorAttributes.containsKey("error.param"));
        assertFalse(((String) errorAttributes.get("embedding_id")).isEmpty());
    }

    @Trace(dispatcher = true)
    private CreateEmbeddingResponse createInTransaction() {
        return createInTransaction(EmbeddingServiceMock.ResponseVariant.FULL);
    }

    @Trace(dispatcher = true)
    private CreateEmbeddingResponse createInTransaction(EmbeddingServiceMock.ResponseVariant responseVariant) {
        NewRelic.addCustomParameter("llm.conversation_id", "conversation-id-value");
        EmbeddingCreateParams params = EmbeddingCreateParams.builder()
                .model(EmbeddingServiceMock.MODEL)
                .input(INPUT)
                .build();
        return new EmbeddingServiceMock(responseVariant).create(params);
    }

    @Trace(dispatcher = true)
    private void createInTransaction(OpenAIException exceptionToThrow) {
        EmbeddingCreateParams params = EmbeddingCreateParams.builder()
                .model(EmbeddingServiceMock.MODEL)
                .input(INPUT)
                .build();
        new EmbeddingServiceMock(exceptionToThrow).create(params);
    }
}
