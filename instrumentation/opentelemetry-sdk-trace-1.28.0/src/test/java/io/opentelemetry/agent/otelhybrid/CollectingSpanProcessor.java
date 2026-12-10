/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package io.opentelemetry.agent.otelhybrid;

import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.ReadWriteSpan;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.sdk.trace.SpanProcessor;

import java.util.ArrayList;
import java.util.List;

/**
 * Records every span that ends on a tracer provider. Unsampled spans are recorded too, with their flag, so tests
 * can check what a {@code BatchSpanProcessor} would drop.
 */
class CollectingSpanProcessor implements SpanProcessor {
    private final List<ReadableSpan> ended = new ArrayList<>();

    @Override
    public void onStart(Context parentContext, ReadWriteSpan span) {
    }

    @Override
    public boolean isStartRequired() {
        return false;
    }

    @Override
    public synchronized void onEnd(ReadableSpan span) {
        ended.add(span);
    }

    @Override
    public boolean isEndRequired() {
        return true;
    }

    synchronized List<ReadableSpan> ended() {
        return new ArrayList<>(ended);
    }

    synchronized void clear() {
        ended.clear();
    }
}
