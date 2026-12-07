/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.Transaction;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public class SlingUtils {
    public static final String HTML_MIME_TYPE = "text/html";
    public static final String BROWSER_MONITORING_CONFIG_KEY = "browser_monitoring.auto_instrument";
    public static final String PRINT_WRITER_CLASS_NAME = "com.nr.agent.instrumentation.sling.NewRelicPrintWriterWrapper";
    public static final String OUTPUT_STREAM_CLASS_NAME = "com.nr.agent.instrumentation.sling.NewRelicOutputStreamWrapper";

    private static final int CACHE_INITIAL_SIZE = 500;
    private static final Map<Object, SlingWrapperStateHolder> WRAPPER_STATE_CACHE;

    static {
        WRAPPER_STATE_CACHE = AgentBridge.collectionFactory.createWeakKeyedCacheWithInitialCapacity(CACHE_INITIAL_SIZE);
    }

    public static void logTransactionDetails() {
        if (AgentBridge.getAgent().getLogger().isLoggable(Level.FINEST)) {
            Transaction txn = AgentBridge.getAgent().getTransaction(false);
            if (txn != null) {
                AgentBridge.getAgent().getLogger().log(Level.FINEST,
                        "Browser monitoring script injected into Sling page, txn={0}, name={1}",
                        txn.toString(), txn.getTransactionName());
            }
        }
    }

    static SlingWrapperStateHolder getFromStateCache(Object key) {
        return WRAPPER_STATE_CACHE.get(key);
    }

    /**
     * Returns the injection state of the current transaction, or null when there is none (nothing
     * could be injected without one).
     * <p>
     * The state is scoped to the transaction rather than the response because containers recycle
     * response objects across requests, which would leave the injected flag set for later requests.
     * The Transaction handed to instrumentation is a shared facade, so the transaction's agent
     * attributes map, which exists once per transaction, is used as the key. The cache compares
     * weak keys by identity.
     */
    public static SlingWrapperStateHolder getCurrentStateHolder() {
        Transaction transaction = AgentBridge.getAgent().getTransaction(false);
        if (transaction == null) {
            return null;
        }

        return getOrCreateStateHolder(transaction.getAgentAttributes());
    }

    /**
     * Returns the state holder for the key, creating it if absent. If two threads race to create
     * the holder, both receive the same winning instance so they share one set of injection flags.
     */
    private static SlingWrapperStateHolder getOrCreateStateHolder(Object key) {
        SlingWrapperStateHolder holder = WRAPPER_STATE_CACHE.get(key);
        if (holder == null) {
            SlingWrapperStateHolder newHolder = new SlingWrapperStateHolder();
            holder = WRAPPER_STATE_CACHE.putIfAbsent(key, newHolder);
            if (holder == null) {
                holder = newHolder;
            }
        }

        return holder;
    }

    public static class SlingWrapperStateHolder {
        // Callers use compareAndSet(false, true) so only one writer injects the script.
        public final AtomicBoolean printWriterInjected = new AtomicBoolean(false);
        public final AtomicBoolean outputStreamInjected = new AtomicBoolean(false);
    }
}
