/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.embeddings;

import com.newrelic.agent.introspec.ErrorEvent;
import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Token;
import com.newrelic.api.agent.Trace;
import com.openai.core.http.Headers;
import com.openai.errors.OpenAIIoException;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.EmbeddingCreateParams;
import com.openai.services.blocking.EmbeddingServiceMock;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.openai.services.blocking.EmbeddingServiceMock.INPUT;
import static com.openai.services.blocking.EmbeddingServiceMock.MODEL;
import static com.openai.services.blocking.EmbeddingServiceMock.REQUEST_ID;
import static com.openai.services.blocking.EmbeddingTestUtil.buildCreateEmbeddingResponse;
import static llm.events.LlmEvent.LLM_EMBEDDING;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking.chat"}, configName = "llm_enabled.yml")
public class EmbeddingInvocationTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void before() {
        introspector.clear();
    }

    @Test
    public void testRecordLlmEventsAsyncWithInactiveTokenStillRecordsEvents() {
        EmbeddingCreateParams params = buildParams();
        CreateEmbeddingResponse embeddingResponse = buildCreateEmbeddingResponse();

        EmbeddingInvocation embeddingInvocation = new EmbeddingInvocation(Collections.emptyMap(), new HashMap<>(), params, embeddingResponse, Headers.builder().build(), REQUEST_ID);
        Token inactiveToken = captureTokenAsLeaf();

        assertFalse("precondition: a token captured on a leaf tracer must be inactive", inactiveToken.isActive());
        embeddingInvocation.recordLlmEventsAsync(System.currentTimeMillis(), inactiveToken);
        assertEquals(1, introspector.getCustomEvents(LLM_EMBEDDING).size());
    }

    @Test
    public void testRecordLlmEventsAsyncLinksIsActive() {
        EmbeddingCreateParams params = buildParams();
        CreateEmbeddingResponse embeddingResponse = buildCreateEmbeddingResponse();

        EmbeddingInvocation embeddingInvocation = new EmbeddingInvocation(Collections.emptyMap(), new HashMap<>(), params, embeddingResponse, Headers.builder().build(), REQUEST_ID);
        Token activeToken = captureActiveToken();

        assertTrue("precondition: a token captured on a non-leaf tracer must be active", activeToken.isActive());
        embeddingInvocation.recordLlmEventsAsync(System.currentTimeMillis(), activeToken);
        assertFalse("token should be expired after linkAndExpire() run", activeToken.isActive());
    }

    @Test
    public void testEmbeddingGenericThrowable() {
        recordGenericThrowableTransaction();

        assertEquals(1, introspector.getCustomEvents(LLM_EMBEDDING).size());
        Event embedding = introspector.getCustomEvents(LLM_EMBEDDING).iterator().next();
        assertEquals(true, embedding.getAttributes().get("error"));

        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> errorAttributes = errorEvent.getAttributes();
        assertEquals(0, errorAttributes.get("http.statusCode"));
        assertFalse("generic Throwable path never populates error.code", errorAttributes.containsKey("error.code"));
        assertFalse("generic Throwable path never populates error.param", errorAttributes.containsKey("error.param"));

    }

    @Test
    public void testEmbeddingMultipleInputs() {
        EmbeddingCreateParams params = buildParamsWithMultipleInputs();
        CreateEmbeddingResponse embeddingResponse = buildCreateEmbeddingResponse();

        EmbeddingInvocation embeddingInvocation = new EmbeddingInvocation(Collections.emptyMap(), new HashMap<>(), params, embeddingResponse, Headers.builder().build(), REQUEST_ID);
        embeddingInvocation.recordLlmEvents(System.currentTimeMillis());

        assertEquals(2, introspector.getCustomEvents(LLM_EMBEDDING).size());

        Set<Object> recordedInputs = new HashSet<>();
        Set<Object> recordedIds = new HashSet<>();

        for (Event event : introspector.getCustomEvents(LLM_EMBEDDING)) {
            Map<String, Object> attributes = event.getAttributes();
            recordedInputs.add(attributes.get("input"));
            recordedIds.add(attributes.get("id"));
        }

        assertEquals(new  HashSet<>(Arrays.asList("input1", "input2")), recordedInputs);
        assertEquals(1, recordedIds.size());
    }

    @Test
    public void testMissingUsageOmitsUsageAttributes() {
        EmbeddingCreateParams params = buildParams();
        CreateEmbeddingResponse embeddingResponse = buildCreateEmbeddingResponse(EmbeddingServiceMock.ResponseVariant.NO_USAGE);

        EmbeddingInvocation invocation = new EmbeddingInvocation(
                Collections.emptyMap(), new HashMap<>(), params, embeddingResponse, Headers.builder().build(), REQUEST_ID);
        invocation.recordLlmEvents(System.currentTimeMillis());

        Event embedding = introspector.getCustomEvents(LLM_EMBEDDING).iterator().next();
        Map<String, Object> attributes = embedding.getAttributes();

        assertFalse(attributes.containsKey("response.usage.prompt_tokens"));
        assertFalse(attributes.containsKey("response.usage.total_tokens"));
        assertFalse(attributes.containsKey("response.usage.completion_tokens"));
    }

    @Test
    public void testNullCreateEmbeddingResponse() {
        EmbeddingCreateParams params = buildParams();

        EmbeddingInvocation invocation = new EmbeddingInvocation(
                Collections.emptyMap(), new HashMap<>(), params, null, Headers.builder().build(), REQUEST_ID);
        invocation.recordLlmEvents(System.currentTimeMillis());

        assertEquals(1, introspector.getCustomEvents(LLM_EMBEDDING).size());

        Event embedding = introspector.getCustomEvents(LLM_EMBEDDING).iterator().next();
        Map<String, Object> attributes = embedding.getAttributes();

        assertFalse(((String) attributes.get("id")).isEmpty());
        assertEquals(MODEL, attributes.get("request.model"));
        assertFalse(attributes.containsKey("response.model"));
        assertEquals(INPUT, attributes.get("input"));
        assertFalse(attributes.containsKey("error"));
        assertFalse(attributes.containsKey("response.usage.prompt_tokens"));
        assertFalse(attributes.containsKey("response.usage.total_tokens"));
        assertEquals(REQUEST_ID, attributes.get("request_id"));
    }

    @Trace(dispatcher = true, leaf = true)
    private Token captureTokenAsLeaf() {
        return NewRelic.getAgent().getTransaction().getToken();
    }

    @Trace(dispatcher = true)
    private Token captureActiveToken() {
        return NewRelic.getAgent().getTransaction().getToken();
    }

    @Trace(dispatcher = true)
    private void recordGenericThrowableTransaction() {
        EmbeddingCreateParams params = buildParams();
        Throwable throwable = new OpenAIIoException("Connection reset", null);

        EmbeddingInvocation invocation = new EmbeddingInvocation(Collections.emptyMap(), new HashMap<>(), params, throwable);

        invocation.recordLlmEmbeddingEvent(System.currentTimeMillis(), 0);
    }

    private EmbeddingCreateParams buildParamsWithMultipleInputs() {
        List<String> arrayOfInputs = new ArrayList<>();
        arrayOfInputs.add("input1");
        arrayOfInputs.add("input2");

        return EmbeddingCreateParams.builder()
                .model(MODEL)
                .inputOfArrayOfStrings(arrayOfInputs)
                .build();
    }

    private EmbeddingCreateParams buildParams() {
        return EmbeddingCreateParams.builder()
                .model(MODEL)
                .input(INPUT)
                .build();
    }
}
