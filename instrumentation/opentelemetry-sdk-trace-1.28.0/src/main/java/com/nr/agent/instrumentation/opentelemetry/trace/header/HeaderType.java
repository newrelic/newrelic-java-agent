/*
 *
 *  * Copyright 2025 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.opentelemetry.trace.header;

public class HeaderType {
    public static final String NEWRELIC = "newrelic";
    public static final String W3C_TRACEPARENT = "traceparent";
    public static final String W3C_TRACESTATE = "tracestate";
}
