/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.deps.java.beans;

/**
 * Stand-in for java.beans.PropertyChangeListener. Bundled dependencies are pointed here by the RelocateJavaBeansReferences build patcher.
 */
public interface PropertyChangeListener extends java.util.EventListener {
    void propertyChange(PropertyChangeEvent event);
}
