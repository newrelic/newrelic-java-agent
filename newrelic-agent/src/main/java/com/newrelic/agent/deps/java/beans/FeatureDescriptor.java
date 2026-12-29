/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.deps.java.beans;

/**
 * Stand-in for java.beans.FeatureDescriptor. Bundled dependencies are pointed here by the RelocateJavaBeansReferences build patcher.
 * It cannot be instantiated because {@link Introspector} never returns one.
 */
public abstract class FeatureDescriptor {
    public abstract String getName();

    public abstract Object getValue(String attributeName);
}
