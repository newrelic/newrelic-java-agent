/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling.fake;

import com.newrelic.api.agent.Trace;

/**
 * Runs a body inside its own transaction. Each call starts a new transaction unless one is already running.
 */
public class TransactionRunner {
    @Trace(dispatcher = true)
    public static void run(Body body) throws Throwable {
        body.run();
    }

    public interface Body {
        void run() throws Throwable;
    }
}
