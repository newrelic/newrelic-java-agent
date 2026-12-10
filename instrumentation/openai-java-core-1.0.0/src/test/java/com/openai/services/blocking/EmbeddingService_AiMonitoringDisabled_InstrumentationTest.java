/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking;

import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.Trace;
import com.openai.models.embeddings.EmbeddingCreateParams;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static com.openai.services.blocking.EmbeddingServiceMock.INPUT;
import static llm.events.LlmEvent.LLM_EMBEDDING;
import static org.junit.Assert.assertEquals;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking"}, configName = "llm_disabled_server_side.yml")
public class EmbeddingService_AiMonitoringDisabled_InstrumentationTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void before() {
        introspector.clear();
    }

    @Test
    public void testAiMonitoringDisabledEmitsNoEvents() {
        createInTransaction();

        // server-side collect_ai:false overrides the local ai_monitoring.enabled:true, so the weave short-circuits
        assertEquals(0, introspector.getCustomEvents(LLM_EMBEDDING).size());
    }

    @Trace(dispatcher = true)
    private void createInTransaction() {
        EmbeddingCreateParams params = EmbeddingCreateParams.builder()
                .model(EmbeddingServiceMock.MODEL)
                .input(INPUT)
                .build();
        new EmbeddingServiceMock().create(params);
    }
}