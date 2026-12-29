/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.deps.java.beans;

/**
 * Stand-in for java.beans.IntrospectionException. Bundled dependencies are pointed here by the RelocateJavaBeansReferences build patcher.
 */
public class IntrospectionException extends Exception {
    public IntrospectionException(String message) {
        super(message);
    }
}
