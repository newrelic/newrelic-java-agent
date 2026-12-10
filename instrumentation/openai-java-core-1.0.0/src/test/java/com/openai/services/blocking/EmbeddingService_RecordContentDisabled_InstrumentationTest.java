/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking;

import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.Trace;
import com.openai.models.embeddings.EmbeddingCreateParams;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Map;

import static com.openai.services.blocking.EmbeddingServiceMock.INPUT;
import static com.openai.services.blocking.EmbeddingServiceMock.MODEL;
import static llm.events.LlmEvent.LLM_EMBEDDING;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking"}, configName = "llm_record_content_disabled.yml")
public class EmbeddingService_RecordContentDisabled_InstrumentationTest {

    private static final EmbeddingServiceMock EMBEDDING_SERVICE_MOCK = new EmbeddingServiceMock();
    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void before() {
        introspector.clear();
    }

    @Test
    public void testRecordContentDisabledOmitsInput() {
        createInTransaction();
        assertEquals(1, introspector.getCustomEvents(LLM_EMBEDDING).size());

        Event embedding = introspector.getCustomEvents(LLM_EMBEDDING).iterator().next();
        Map<String, Object> attributes = embedding.getAttributes();

        assertFalse(attributes.containsKey("input"));
        assertEquals("openai",  attributes.get("vendor"));
        assertEquals(MODEL, attributes.get("request.model"));
        assertNotNull(attributes.get("id"));
        assertEquals(10, attributes.get("response.usage.prompt_tokens"));
        assertEquals(10, attributes.get("response.usage.total_tokens"));
    }

    @Trace(dispatcher = true)
    private void createInTransaction() {
        EmbeddingCreateParams params = EmbeddingCreateParams.builder()
                .model(MODEL)
                .input(INPUT)
                .build();
       EMBEDDING_SERVICE_MOCK.create(params);
    }
}