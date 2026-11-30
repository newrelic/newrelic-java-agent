/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.instrumentation.lambda.crac;

import com.amazonaws.services.lambda.crac.Context;
import com.amazonaws.services.lambda.crac.ContextImpl;
import com.amazonaws.services.lambda.crac.Resource;
import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.NoOpServerlessApi;
import com.newrelic.agent.bridge.ServerlessApi;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "com.amazonaws.services.lambda.crac" })
public class ContextImplInstrumentationTest {

    private ServerlessApi originalServerlessApi;
    private RecordingServerlessApi recordingServerlessApi;

    @Before
    public void replaceServerlessApi() {
        originalServerlessApi = AgentBridge.serverlessApi;
        recordingServerlessApi = new RecordingServerlessApi();
        AgentBridge.serverlessApi = recordingServerlessApi;
    }

    @After
    public void restoreServerlessApi() {
        AgentBridge.serverlessApi = originalServerlessApi;
    }

    @Test
    public void afterRestoreNotifiesTheAgent() throws Exception {
        new ContextImpl().afterRestore(null);

        assertEquals(1, recordingServerlessApi.restoreCount);
    }

    @Test
    public void agentIsNotifiedBeforeCustomerRestoreHooks() throws Exception {
        ContextImpl context = new ContextImpl();
        CustomerResource customerResource = new CustomerResource(recordingServerlessApi);
        context.register(customerResource);

        context.afterRestore(null);

        assertTrue("Customer hook ran", customerResource.restored);
        assertEquals("Agent was notified before the customer hook ran", 1, customerResource.agentRestoreCountWhenRestored);
    }

    private static final class RecordingServerlessApi extends NoOpServerlessApi {
        private int restoreCount;

        @Override
        public void afterSnapStartRestore() {
            restoreCount++;
        }
    }

    private static final class CustomerResource implements Resource {
        private final RecordingServerlessApi serverlessApi;
        private boolean restored;
        private int agentRestoreCountWhenRestored = -1;

        private CustomerResource(RecordingServerlessApi serverlessApi) {
            this.serverlessApi = serverlessApi;
        }

        @Override
        public void beforeCheckpoint(Context<? extends Resource> context) {
        }

        @Override
        public void afterRestore(Context<? extends Resource> context) {
            restored = true;
            agentRestoreCountWhenRestored = serverlessApi.restoreCount;
        }
    }
}
