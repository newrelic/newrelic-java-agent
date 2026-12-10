/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.opentelemetry.trace;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;

import java.util.Map;

/**
 * Helper class for turning a map of attributes into an OTel Attributes object.
 */
public class AttributesHelper {
    private AttributesHelper() {
    }

    public static Attributes toAttributes(Map<String, Object> attributes) {
        AttributesBuilder builder = Attributes.builder();
        attributes.forEach((key, value) -> {
            if (value instanceof String) {
                builder.put(key, (String) value);
            } else if (value instanceof Float || value instanceof Double) {
                builder.put(key, ((Number) value).doubleValue());
            } else if (value instanceof Number) {
                builder.put(key, ((Number) value).longValue());
            }
        });
        return builder.build();
    }
}
