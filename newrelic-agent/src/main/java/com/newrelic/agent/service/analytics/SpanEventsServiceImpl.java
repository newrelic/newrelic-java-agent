/*
 *
 *  * Copyright 2020 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.service.analytics;

import com.newrelic.agent.Agent;
import com.newrelic.agent.Harvestable;
import com.newrelic.agent.MetricNames;
import com.newrelic.agent.Transaction;
import com.newrelic.agent.TransactionData;
import com.newrelic.agent.TransactionListener;
import com.newrelic.agent.config.AgentConfig;
import com.newrelic.agent.config.AgentConfigListener;
import com.newrelic.agent.config.SpanEventsConfig;
import com.newrelic.agent.interfaces.ReservoirManager;
import com.newrelic.agent.interfaces.SamplingPriorityQueue;
import com.newrelic.agent.model.LinkOnSpan;
import com.newrelic.agent.model.SpanEvent;
import com.newrelic.agent.service.AbstractService;
import com.newrelic.agent.service.ServiceFactory;
import com.newrelic.agent.stats.StatsEngine;
import com.newrelic.agent.stats.StatsService;
import com.newrelic.agent.stats.StatsWork;
import com.newrelic.agent.stats.TransactionStats;
import com.newrelic.agent.tracers.Tracer;
import com.newrelic.agent.util.SpanEventMerger;
import com.newrelic.api.agent.NewRelic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * The {@link SpanEventsServiceImpl} collects span events and transmits them to the collectors.
 * <p>
 * Ideally, all span events are stored until harvest and then transmitted. If the number of events exceeds a
 * configurable limit, events are replaced using a "reservoir" priority sampling algorithm.
 * <p>
 * This service can be configured using {@code span_events} with {@code enabled} or {@code max_samples_stored}.
 */
public class SpanEventsServiceImpl extends AbstractService implements AgentConfigListener, SpanEventsService, TransactionListener {

    private final ReservoirManager<SpanEvent> reservoirManager;
    private final ReservoirManager.EventSender<SpanEvent> collectorSender;
    private final Consumer<SpanEvent> eventBackendStorage;
    private final SpanEventCreationDecider spanEventCreationDecider;
    private final List<Harvestable> harvestables = new ArrayList<>();
    private final TracerToSpanEvent tracerToSpanEvent;

    private volatile SpanEventsConfig spanEventsConfig;

    private static final int MAX_LINKS_ON_SPAN = 100;

    public SpanEventsServiceImpl(Builder builder) {
        super(SpanEventsServiceImpl.class.getSimpleName());
        this.reservoirManager = builder.reservoirManager;
        this.collectorSender = builder.collectorSender;
        this.eventBackendStorage = builder.eventBackendStorage;
        this.spanEventCreationDecider = builder.spanEventCreationDecider;
        this.tracerToSpanEvent = builder.tracerToSpanEvent;
        this.spanEventsConfig = builder.spanEventsConfig;
    }

    @Override
    public void dispatcherTransactionFinished(TransactionData transactionData, TransactionStats transactionStats) {
        // If this transaction is sampled and span events are enabled we should generate all of the transaction segment events
        if (isSpanEventsEnabled() && spanEventCreationDecider.shouldCreateSpans(transactionData)) {
            // This is where all Transaction Segment Spans gets created. To only send specific types of Span Events, handle that here.
            Transaction.PartialSampleType partialSampleType = transactionData.getPartialSampleType();
            if (Agent.isDebugEnabled()) {
                Agent.LOG.log(Level.FINEST, "Creating spans for tx {0} using partialSampleType {1}",
                        transactionData.getTraceId(), partialSampleType);
            }

            // Temporary replacement, #NRCT
            // Replaces spans = partialSampleType != null ? createPartialGranularitySpanEvents : createFullGranularitySpanEvents
            List<SpanEvent> spans = createFullGranularitySpanEvents(transactionData, transactionStats);
            for (SpanEvent span : spans) {
                storeEvent(span);
            }
        }
    }

    private List<SpanEvent> createPartialGranularitySpanEvents(TransactionData transactionData, TransactionStats transactionStats, Transaction.PartialSampleType partialSampleType) {
        boolean removeNonEssentialAttrs = Transaction.PartialSampleType.COMPACT.equals(partialSampleType) || Transaction.PartialSampleType.ESSENTIAL.equals(partialSampleType);
        boolean groupExternals = Transaction.PartialSampleType.COMPACT.equals(partialSampleType);
        boolean ignoreErrorPriority = transactionData.isIgnoreErrorPriority(); // if ignore, then report the last exception, otherwise the first
        List<SpanEvent> spans = new ArrayList<>();

        Tracer rootTracer = transactionData.getRootTracer();
        SpanEvent rootSpan = createSafely(transactionData, rootTracer, true, transactionStats, removeNonEssentialAttrs);
        // no need to add rootSpan to the list yet, we don't need to consider it during merging, add it later

        if (rootSpan == null) {
            Agent.LOG.log(Level.FINER, "Root span partial granularity failed to be created for trace id: {0}, either the reservoir is full, or there was an error.  No other spans will be created",
                    transactionData.getTraceId());
            return spans;
        }

        rootSpan.clearEventOnSpanEvents();
        rootSpan.getIntrinsics().put("nr.pg", true);

        float txDurationSeconds = transactionData.getDurationInMillis() / 1000.0f;
        if (txDurationSeconds > rootSpan.getDuration()) {
            Agent.LOG.log(Level.FINEST, "Transaction duration was longer than root span, adding nr.transactionDuration attribute with seconds value of: {0}", txDurationSeconds);
            rootSpan.getIntrinsics().put("nr.transactionDuration", txDurationSeconds); // seconds
        }

        int spanCountIfThisHadBeenFullGranularity = 1; // count the root span created above

        Collection<Tracer> tracers = transactionData.getTracers();
        Map<String, SpanEvent> droppedSpansById = new HashMap<>();
        for (Tracer tracer : tracers) {
            if (tracer.isTransactionSegment()) {
                spanCountIfThisHadBeenFullGranularity++;
                SpanEvent span = createSafely(transactionData, tracer, false, transactionStats, removeNonEssentialAttrs);
                if (span == null || !span.shouldBeKeptForPartialGranularity()) {
                    if (span != null) {
                        droppedSpansById.put(span.getGuid(), span);
                    }
                    Agent.LOG.log(Level.FINEST, "Dropping {0} span {1} named {2} for trace id {3}",
                            span.getType(), span.getGuid(), span.getName(), transactionData.getTraceId());
                    continue; // don't add it to the list
                }
                // we have a valid span for partial granularity

                if (groupExternals) {
                    // mode is COMPACT, everything will be re-parented to the root span
                    if (Agent.isDebugEnabled()) {
                        Agent.LOG.log(Level.FINEST, "Re-parenting span: {0} from parent {1} to root span {2}",
                                span.getGuid(), span.getParentId(), rootSpan.getGuid());
                    }
                    span.updateParentSpanId(rootSpan.getGuid());
                }
                span.clearEventOnSpanEvents();
                spans.add(span);
            }
        }

        // don't forget the root span!
        spans.add(rootSpan);

        reparentLinksFromDroppedSpans(spans, droppedSpansById);
        if (groupExternals) {
            spans = SpanEventMerger.findGroupsAndMergeSpans(spans, ignoreErrorPriority);
        } else {
            reparentSpans(spans, droppedSpansById);
        }

        trimLinkOnSpanEvents(spans);

        NewRelic.incrementCounter(
                "Supportability/DistributedTrace/PartialGranularity/"+partialSampleType+"/Span/Instrumented",
                spanCountIfThisHadBeenFullGranularity);
        NewRelic.incrementCounter(
                "Supportability/DistributedTrace/PartialGranularity/"+partialSampleType+"/Span/Kept",
                spans.size());

        return spans;
    }

    private void reparentSpans(List<SpanEvent> spans, Map<String, SpanEvent> droppedSpansById) {
        if (droppedSpansById == null) return;
        for (SpanEvent span : spans) {
            // if this span's parent was dropped, we need to re-parent it
            if (droppedSpansById.containsKey(span.getParentId())) {
                String newParentId = getClosestKeptAncestorSpan(span, spans, droppedSpansById);
                if (Agent.isDebugEnabled()) {
                    Agent.LOG.log(Level.FINEST, "Re-parenting span: {0} from parent {1} to {2}",
                            span.getGuid(), span.getParentId(), newParentId);
                }
                span.updateParentSpanId(newParentId);
            }
        }
    }

    private void trimLinkOnSpanEvents(List<SpanEvent> spans) {
        for (SpanEvent span : spans) {
            if (span.getLinkOnSpanEvents() == null || span.getLinkOnSpanEvents().size() <= MAX_LINKS_ON_SPAN) continue;
            int oldSize = span.getLinkOnSpanEvents().size();
            // clear everything after the max and report the metric
            span.getLinkOnSpanEvents().subList(MAX_LINKS_ON_SPAN, oldSize).clear();
            if (Agent.isDebugEnabled()) {
                Agent.LOG.log(Level.FINEST, "Span: {0} had too many Span Links: {1}, trimmed to: {2}",
                        span.getGuid(), oldSize, span.getLinkOnSpanEvents().size());
            }
            NewRelic.incrementCounter(
                    "Supportability/Java/SpanEvent/Links/Dropped",
                    (oldSize-MAX_LINKS_ON_SPAN));
        }
    }

    private void reparentLinksFromDroppedSpans(List<SpanEvent> keptSpans, Map<String, SpanEvent> droppedSpansById) {
        for (SpanEvent droppedSpan : droppedSpansById.values()) {
            List<LinkOnSpan> links = droppedSpan.getLinkOnSpanEvents();
            if (links == null || links.size() == 0) continue;

            String newParentId = getClosestKeptAncestorSpan(droppedSpan, keptSpans, droppedSpansById);
            if (Agent.isDebugEnabled()) {
                Agent.LOG.log(Level.FINEST, "Span: {0} had {1} Span Link(s) to re-parent to span: {2}",
                        droppedSpan.getGuid(), links.size(), newParentId);
            }
            for (SpanEvent keptSpan : keptSpans) {
                if (newParentId.equals(keptSpan.getGuid())) {
                    keptSpan.reparentLinksOnSpansToThisSpan(links);
                }
            }
        }
    }

    private String getClosestKeptAncestorSpan(SpanEvent span, List<SpanEvent> keptSpans, Map<String, SpanEvent> droppedSpansById) {
        String origParentId = span.getParentId();
        String parentId = origParentId;
        // should never really need this counter if the tracer/span tree was constructed
        // correctly, but just in case, let's not go into an infinite loop
        int count = 0;
        while (droppedSpansById.containsKey(parentId) && count < droppedSpansById.size()) {
            parentId = droppedSpansById.get(parentId).getParentId();
            count++;
        }
        if (droppedSpansById.containsKey(parentId)) {
            // with a properly constructed span chain, this should really never happen, but log it if it does
            Agent.LOG.log(Level.FINE, "Unable to find a kept ancestor for span {0} on trace id {1}, using original parent id",
                    span.getGuid(), span.getTraceId());
            parentId = origParentId;
        }

        return parentId;
    }

    private List<SpanEvent> createFullGranularitySpanEvents(TransactionData transactionData, TransactionStats transactionStats) {
        Collection<Tracer> tracers = transactionData.getTracers();
        List<SpanEvent> spans = new ArrayList<>(tracers.size()+1);
        Tracer rootTracer = transactionData.getRootTracer();
        SpanEvent rootSpan = createSafely(transactionData, rootTracer, true, transactionStats, false);
        if (rootSpan != null) {
            spans.add(rootSpan);
        }

        for (Tracer tracer : tracers) {
            if (tracer.isTransactionSegment()) {
                SpanEvent span = createSafely(transactionData, tracer, false, transactionStats, false);
                if (span != null) spans.add(span);
            }
        }

        return spans;
    }

    private SpanEvent createSafely(TransactionData transactionData, Tracer rootTracer, boolean isRoot, TransactionStats transactionStats, boolean removeNonEssentialAttrs) {
        try {
            return createSpanEvent(rootTracer, transactionData, isRoot, transactionStats, removeNonEssentialAttrs);
        } catch (Throwable t) {
            Agent.LOG.log(Level.FINER, t, "An error occurred creating span event for tracer: {0} in tx: {1}", rootTracer, transactionData);
        }
        return null;
    }

    private SpanEvent createSpanEvent(Tracer tracer, TransactionData transactionData, boolean isRoot,
            TransactionStats transactionStats, boolean removeNonEssentialAttrs) {

        String appName = transactionData.getApplicationName();
        SamplingPriorityQueue<SpanEvent> reservoir = getOrCreateDistributedSamplingReservoir(appName);
        if (reservoir.isFull() && reservoir.getMinPriority() >= transactionData.getPriority()) {
            // The reservoir is full and this event wouldn't make it in, so lets prevent some object allocations
            reservoir.incrementNumberOfTries();
            return null;
        }

        return tracerToSpanEvent.createSpanEvent(tracer, transactionData, transactionStats, isRoot, removeNonEssentialAttrs);
    }

    /**
     * Builds span events with the same attribute filtering, SQL obfuscation and high-security rules as this service,
     * for instrumentation that exports every span of a transaction itself (the LaunchDarkly span export in the
     * OpenTelemetry trace modules).
     */
    public TracerToSpanEvent getTracerToSpanEvent() {
        return tracerToSpanEvent;
    }

    @Override
    public void harvestEvents(final String appName) {
        if (!spanEventsConfig.isEnabled() || reservoirManager.getMaxSamplesStored() <= 0) {
            clearReservoir();
            return;
        }
        long startTimeInNanos = System.nanoTime();
        final ReservoirManager.HarvestResult result = reservoirManager.attemptToSendReservoir(appName, collectorSender, logger);
        if (result != null) {
            final long durationInNanos = System.nanoTime() - startTimeInNanos;
            ServiceFactory.getStatsService().doStatsWork(new StatsWork() {
                @Override
                public void doWork(StatsEngine statsEngine) {
                    recordSupportabilityMetrics(statsEngine, durationInNanos, result.sent, result.seen);
                }

                @Override
                public String getAppName() {
                    return appName;
                }
            },  "HarvestResult");
        }
    }

    private void recordSupportabilityMetrics(StatsEngine statsEngine, long durationInNanos, int numberOfEventsSent, int numberOfEventsSeen) {
        statsEngine.getStats(MetricNames.SUPPORTABILITY_SPAN_EVENT_TOTAL_EVENTS_SENT)
                .incrementCallCount(numberOfEventsSent);
        statsEngine.getStats(MetricNames.SUPPORTABILITY_SPAN_EVENT_TOTAL_EVENTS_SEEN)
                .incrementCallCount(numberOfEventsSeen);
        statsEngine.getStats(MetricNames.SUPPORTABILITY_SPAN_EVENT_TOTAL_EVENTS_DISCARDED)
                .incrementCallCount(numberOfEventsSeen - numberOfEventsSent);
        statsEngine.getResponseTimeStats(MetricNames.SUPPORTABILITY_SPAN_SERVICE_EVENT_HARVEST_TRANSMIT)
                .recordResponseTime(durationInNanos, TimeUnit.NANOSECONDS);
    }

    @Override
    public String getEventHarvestIntervalMetric() {
        return MetricNames.SUPPORTABILITY_SPAN_SERVICE_EVENT_HARVEST_INTERVAL;
    }

    @Override
    public String getReportPeriodInSecondsMetric() {
        return MetricNames.SUPPORTABILITY_SPAN_EVENT_SERVICE_REPORT_PERIOD_IN_SECONDS;
    }

    @Override
    public String getEventHarvestLimitMetric() {
        return MetricNames.SUPPORTABILITY_SPAN_EVENT_DATA_HARVEST_LIMIT;
    }


    @Override
    public boolean isEnabled() {
        return spanEventsConfig.isEnabled();
    }

    private boolean isSpanEventsEnabled() {
        return spanEventsConfig.isEnabled() && reservoirManager.getMaxSamplesStored() > 0;
    }

    @Override
    protected void doStart() throws Exception {
        if (isEnabled()) {
            // track feature for angler
            StatsService statsService = ServiceFactory.getServiceManager().getStatsService();
            statsService.getMetricAggregator().incrementCounter(MetricNames.SUPPORTABILITY_SPAN_EVENTS);
        }
    }

    @Override
    protected void doStop() throws Exception {
        ServiceFactory.getTransactionService().removeTransactionListener(this);
        removeHarvestables();
        clearReservoir();
    }

    private void removeHarvestables() {
        for (Harvestable harvestable : harvestables) {
            ServiceFactory.getHarvestService().removeHarvestable(harvestable);
        }
    }

    @Override
    public void storeEvent(SpanEvent event) {
        eventBackendStorage.accept(event);
    }

    @Override
    public int getMaxSamplesStored() {
        return reservoirManager.getMaxSamplesStored();
    }

    /**
     * For the setting to take effect, the reservoir must be re-created. Callers should harvest pending events before calling this.
     */
    @Override
    public void setMaxSamplesStored(int maxSamplesStored) {
        reservoirManager.setMaxSamplesStored(maxSamplesStored);
    }

    @Override
    public void clearReservoir() {
        reservoirManager.clearReservoir();
    }

    @Override
    public void addHarvestableToService(String appName) {
            Harvestable harvestable = new SpanEventHarvestableImpl(this, appName);
            ServiceFactory.getHarvestService().addHarvestable(harvestable);
            harvestables.add(harvestable);
    }

    @Override
    public void configChanged(String appName, AgentConfig agentConfig) {
        boolean wasEnabled = isEnabled();
        spanEventsConfig = agentConfig.getSpanEventsConfig();

        if (!wasEnabled && isEnabled()) {
            // track feature for angler
            StatsService statsService = ServiceFactory.getServiceManager().getStatsService();
            statsService.getMetricAggregator().incrementCounter(MetricNames.SUPPORTABILITY_SPAN_EVENTS);
        }
    }

    @Override
    public SamplingPriorityQueue<SpanEvent> getOrCreateDistributedSamplingReservoir(String appName) {
        return reservoirManager.getOrCreateReservoir(appName);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private AgentConfig agentConfig;
        private ReservoirManager<SpanEvent> reservoirManager;
        private ReservoirManager.EventSender<SpanEvent> collectorSender;
        private Consumer<SpanEvent> eventBackendStorage;
        private SpanEventCreationDecider spanEventCreationDecider;
        private SpanEventsConfig spanEventsConfig;
        private TracerToSpanEvent tracerToSpanEvent;

        public Builder agentConfig(AgentConfig agentConfig) {
            this.agentConfig = agentConfig;
            return this;
        }

        public Builder reservoirManager(ReservoirManager<SpanEvent> reservoirManager) {
            this.reservoirManager = reservoirManager;
            return this;
        }

        public Builder collectorSender(ReservoirManager.EventSender<SpanEvent> collectorSender) {
            this.collectorSender = collectorSender;
            return this;
        }

        public Builder eventBackendStorage(Consumer<SpanEvent> eventBackendStorage) {
            this.eventBackendStorage = eventBackendStorage;
            return this;
        }

        public Builder spanEventCreationDecider(SpanEventCreationDecider decider) {
            this.spanEventCreationDecider = decider;
            return this;
        }

        public Builder spanEventsConfig(SpanEventsConfig spanEventsConfig) {
            this.spanEventsConfig = spanEventsConfig;
            return this;
        }

        public Builder tracerToSpanEvent(TracerToSpanEvent tracerToSpanEvent) {
            this.tracerToSpanEvent = tracerToSpanEvent;
            return this;
        }

        public SpanEventsServiceImpl build() {
            if (spanEventsConfig == null) {
                spanEventsConfig = agentConfig.getSpanEventsConfig();
            }
            return new SpanEventsServiceImpl(this);
        }
    }
}
