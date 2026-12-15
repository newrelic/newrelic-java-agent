/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.amazonaws.services.lambda.crac;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.api.agent.weaver.MatchType;
import com.newrelic.api.agent.weaver.Weave;
import com.newrelic.api.agent.weaver.Weaver;

/**
 * The Lambda runtime calls this once when SnapStart restores an environment from a snapshot. The agent's own CRaC
 * hooks (registered through org.crac) never run on Lambda, because the agent's classloader can't see the Lambda
 * runtime's CRaC classes.
 */
@Weave(type = MatchType.ExactClass, originalName = "com.amazonaws.services.lambda.crac.ContextImpl")
public class ContextImpl_Instrumentation {

    public void afterRestore(Context<? extends Resource> context) throws RestoreException {
        // Runs before restore hooks, so IDs cannot be generated from the snapshot's state
        AgentBridge.serverlessApi.afterSnapStartRestore();
        Weaver.callOriginal();
    }
}
