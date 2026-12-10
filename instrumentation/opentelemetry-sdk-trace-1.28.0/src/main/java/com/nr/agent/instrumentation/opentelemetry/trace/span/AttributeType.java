/*
 *
 *  * Copyright 2025 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.opentelemetry.trace.span;

public enum AttributeType {
    Port, Host, StatusCode, Method, Route, Component, Queue, RoutingKey, DBName,
    DBOperation, DBSystem, DBStatement, DBTable, ExternalProcedure
}
