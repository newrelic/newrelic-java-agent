/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.deps.java.beans;

/**
 * Stand-in for java.beans.Introspector. Bundled dependencies are pointed here by the RelocateJavaBeansReferences build patcher.
 * Bean introspection is not available to the agent's bundled libraries. Callers already handle
 * {@link IntrospectionException}, so they fail the same way they would for an uninspectable class.
 */
public final class Introspector {
    private Introspector() {
    }

    public static BeanInfo getBeanInfo(Class<?> beanClass) throws IntrospectionException {
        throw new IntrospectionException("Bean introspection of " + beanClass.getName()
                + " is not supported by the New Relic agent's bundled libraries.");
    }
}
