/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.deps.java.beans;

/**
 * Stand-in for java.beans.PropertyChangeSupport. Bundled dependencies are pointed here by the RelocateJavaBeansReferences build patcher.
 * Only the circuit breakers in the bundled commons-lang3 use it, and the agent does not use those.
 */
public class PropertyChangeSupport {
    private static final String UNSUPPORTED_MESSAGE =
            "Property change support is not available in the New Relic agent's bundled libraries.";

    public PropertyChangeSupport(Object source) {
    }

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        throw new UnsupportedOperationException(UNSUPPORTED_MESSAGE);
    }

    public void removePropertyChangeListener(PropertyChangeListener listener) {
        throw new UnsupportedOperationException(UNSUPPORTED_MESSAGE);
    }

    public void firePropertyChange(String propertyName, boolean oldValue, boolean newValue) {
        throw new UnsupportedOperationException(UNSUPPORTED_MESSAGE);
    }
}
