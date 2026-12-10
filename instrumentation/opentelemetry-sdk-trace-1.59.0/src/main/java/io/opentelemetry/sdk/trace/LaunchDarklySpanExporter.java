/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package io.opentelemetry.sdk.trace;

import com.newrelic.agent.Agent;
import com.newrelic.agent.IRPMService;
import com.newrelic.agent.TransactionData;
import com.newrelic.agent.TransactionListener;
import com.newrelic.agent.attributes.AttributeNames;
import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.model.EventOnSpan;
import com.newrelic.agent.model.SpanEvent;
import com.newrelic.agent.service.ServiceFactory;
import com.newrelic.agent.service.analytics.TracerToSpanEvent;
import com.newrelic.agent.stats.TransactionStats;
import com.newrelic.agent.tracers.Tracer;
import com.newrelic.api.agent.NewRelic;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.sdk.common.InstrumentationScopeInfo;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.data.EventData;
import io.opentelemetry.sdk.trace.data.StatusData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/**
 * Exports the spans of every finished transaction to the LaunchDarkly observability plugin's tracer provider,
 * whether or not New Relic samples the transaction. Runs before New Relic's own span-event sampling, on the thread
 * that finishes the transaction.
 * <p>
 * Each New Relic tracer that is a transaction segment becomes one OpenTelemetry span with the same trace ID, span ID
 * and parent span ID as the New Relic span event. Tracers that came from OpenTelemetry spans are skipped: the bridge
 * already handed those spans to the plugin when they ended.
 * <p>
 * Each span is built from the New Relic span event for its tracer, made by the span events service's
 * {@link TracerToSpanEvent}, so the attributes LaunchDarkly gets follow the same attribute filters, SQL obfuscation
 * and high-security rules as the spans New Relic sends. The few OpenTelemetry attribute names that LaunchDarkly reads
 * are added from New Relic's.
 * <p>
 * Every span also carries the application's New Relic entity GUID and the link to the application in New Relic, so
 * LaunchDarkly can link back to it. The names match the Python agent's.
 * <p>
 * Spans are handed straight to the provider's span processor, never through the OpenTelemetry {@code Tracer} API,
 * which the bridge would turn back into New Relic tracers.
 */
final class LaunchDarklySpanExporter implements TransactionListener {
    static final String SCOPE_NAME = "newrelic";

    private static final String METRIC_SPANS = "Supportability/Java/LaunchDarkly/SpanExport/Spans";
    private static final String METRIC_ERROR = "Supportability/Java/LaunchDarkly/SpanExport/Error";

    private static final AttributeKey<String> HTTP_ROUTE = AttributeKey.stringKey("http.route");
    private static final AttributeKey<String> HTTP_REQUEST_METHOD = AttributeKey.stringKey("http.request.method");
    private static final AttributeKey<Long> HTTP_RESPONSE_STATUS_CODE = AttributeKey.longKey("http.response.status_code");
    private static final AttributeKey<String> URL_FULL = AttributeKey.stringKey("url.full");
    static final AttributeKey<String> ENTITY_GUID = AttributeKey.stringKey("nr.entity.guid");
    static final AttributeKey<String> ENTITY_URL = AttributeKey.stringKey("nr.entity.url");
    private static final AttributeKey<String> EXCEPTION_TYPE = AttributeKey.stringKey("exception.type");
    private static final AttributeKey<String> EXCEPTION_MESSAGE = AttributeKey.stringKey("exception.message");
    private static final String EXCEPTION_EVENT_NAME = "exception";

    private static final String HTTP_URL = "http.url";
    private static final String ERROR_CLASS = "error.class";
    private static final String ERROR_MESSAGE = "error.message";
    private static final String ERROR_EXPECTED = "error.expected";
    private static final String SPAN_KIND = "span.kind";
    private static final String TIMESTAMP = "timestamp";

    // Span event intrinsics that the OpenTelemetry span already carries as its IDs, name, kind and times. The New
    // Relic sampling intrinsics are left out too: LaunchDarkly gets every span, so they would only mislead.
    private static final Set<String> SPAN_FIELD_INTRINSICS = new HashSet<>(Arrays.asList(
            "type", "traceId", "guid", "parentId", "name", "timestamp", "duration", SPAN_KIND, "sampled", "priority"));

    private final TracerSharedState sharedState;
    private final TracerToSpanEvent tracerToSpanEvent;
    private final InstrumentationScopeInfo scope;
    private final AtomicBoolean failureLogged = new AtomicBoolean();

    LaunchDarklySpanExporter(TracerSharedState sharedState, TracerToSpanEvent tracerToSpanEvent) {
        this.sharedState = sharedState;
        this.tracerToSpanEvent = tracerToSpanEvent;
        this.scope = InstrumentationScopeInfo.builder(SCOPE_NAME).setVersion(Agent.getVersion()).build();
    }

    @Override
    public void dispatcherTransactionFinished(TransactionData transactionData, TransactionStats transactionStats) {
        // TransactionService stops calling the remaining listeners if one throws, so nothing may escape.
        try {
            if (sharedState.hasBeenShutdown() || !sharedState.getActiveSpanProcessor().isEndRequired()) {
                return;
            }
            Attributes entityAttributes = entityAttributes(ServiceFactory.getRPMServiceManager().getRPMService(transactionData.getApplicationName()));
            List<ReadableSpan> spans = toSpans(tracerToSpanEvent, transactionData, transactionStats, entityAttributes, sharedState.getResource(),
                    scope);
            SpanProcessor processor = sharedState.getActiveSpanProcessor();
            for (ReadableSpan span : spans) {
                processor.onEnd(span);
            }
            if (!spans.isEmpty()) {
                NewRelic.incrementCounter(METRIC_SPANS, spans.size());
            }
        } catch (Throwable t) {
            NewRelic.incrementCounter(METRIC_ERROR);
            if (failureLogged.compareAndSet(false, true)) {
                AgentBridge.getAgent().getLogger().log(Level.FINE, t,
                        "LaunchDarkly integration: failed to export the spans of a transaction to the LaunchDarkly observability plugin."
                                + " New Relic data is unaffected. Later failures are logged at FINEST.");
            } else {
                AgentBridge.getAgent().getLogger().log(Level.FINEST, t, "LaunchDarkly integration: failed to export the spans of a transaction.");
            }
        }
    }

    /**
     * Converts a finished transaction into OpenTelemetry spans, root first. LaunchDarkly's sampler drops a span's
     * children only when they are in the same export batch, so a transaction's spans are handed over together.
     */
    static List<ReadableSpan> toSpans(TracerToSpanEvent tracerToSpanEvent, TransactionData transactionData, TransactionStats transactionStats,
            Attributes entityAttributes, Resource resource, InstrumentationScopeInfo scope) {
        Tracer root = transactionData.getRootTracer();
        if (root == null) {
            return Collections.emptyList();
        }
        Collection<Tracer> tracers = transactionData.getTracers();
        List<ReadableSpan> spans = new ArrayList<>(tracers.size() + 1);
        SpanTiming timing = new SpanTiming(root);

        if (!LaunchDarklyIntegration.isOpenTelemetryTracer(root)) {
            spans.add(toSpan(tracerToSpanEvent, transactionData, transactionStats, root, true, timing, entityAttributes, resource, scope));
        }
        for (Tracer tracer : tracers) {
            if (tracer != root && tracer.isTransactionSegment() && !LaunchDarklyIntegration.isOpenTelemetryTracer(tracer)) {
                spans.add(toSpan(tracerToSpanEvent, transactionData, transactionStats, tracer, false, timing, entityAttributes, resource, scope));
            }
        }
        return spans;
    }

    private static ReadableSpan toSpan(TracerToSpanEvent tracerToSpanEvent, TransactionData transactionData, TransactionStats transactionStats,
            Tracer tracer, boolean isRoot, SpanTiming timing, Attributes entityAttributes, Resource resource, InstrumentationScopeInfo scope) {
        SpanEvent spanEvent = tracerToSpanEvent.createSpanEvent(tracer, transactionData, transactionStats, isRoot, false);
        Map<String, Object> agentAttributes = spanEvent.getAgentAttributes();

        String traceId = spanEvent.getTraceId();
        SpanContext spanContext = SpanContext.create(traceId, spanEvent.getGuid(), TraceFlags.getSampled(), TraceState.getDefault());
        long startEpochNanos = timing.startEpochNanos(tracer);
        long endEpochNanos = startEpochNanos + tracer.getDuration();

        AttributesBuilder attributes = Attributes.builder();
        for (Map.Entry<String, Object> intrinsic : spanEvent.getIntrinsics().entrySet()) {
            if (!SPAN_FIELD_INTRINSICS.contains(intrinsic.getKey())) {
                put(attributes, intrinsic.getKey(), intrinsic.getValue());
            }
        }
        putAll(attributes, agentAttributes);
        putAll(attributes, spanEvent.getUserAttributesCopy());
        putOpenTelemetryAttributes(attributes, agentAttributes, isRoot && transactionData.isWebTransaction());
        attributes.putAll(entityAttributes);

        List<EventData> events = toEvents(spanEvent.getEventOnSpanEvents(), startEpochNanos);
        StatusData status = StatusData.unset();
        Object errorClass = agentAttributes.get(ERROR_CLASS);
        if (errorClass != null) {
            if (!Boolean.TRUE.equals(agentAttributes.get(ERROR_EXPECTED))) {
                status = StatusData.error();
            }
            if (transactionData.getThrowable() != null && transactionData.getThrowable().throwable != null) {
                events.add(exceptionEvent(errorClass, agentAttributes.get(ERROR_MESSAGE), endEpochNanos));
            }
        }

        SpanKind kind = isRoot && transactionData.isWebTransaction() ? SpanKind.SERVER : kind(spanEvent.getIntrinsics().get(SPAN_KIND));
        return new ExportedSpan(spanEvent.getName(), kind, spanContext, parentSpanContext(spanEvent.getParentId(), traceId), startEpochNanos,
                endEpochNanos, attributes.build(), events, status, resource, scope);
    }

    /**
     * The entity GUID and application link come from the collector's connect response, so they are missing until
     * the application has connected, and for an application name the agent doesn't know.
     */
    static Attributes entityAttributes(IRPMService rpmService) {
        if (rpmService == null) {
            return Attributes.empty();
        }
        AttributesBuilder attributes = Attributes.builder();
        putIfNotEmpty(attributes, ENTITY_GUID, rpmService.getEntityGuid());
        putIfNotEmpty(attributes, ENTITY_URL, rpmService.getApplicationLink());
        return attributes.build();
    }

    private static void putIfNotEmpty(AttributesBuilder attributes, AttributeKey<String> key, String value) {
        if (value != null && !value.isEmpty()) {
            attributes.put(key, value);
        }
    }

    private static SpanKind kind(Object spanKind) {
        if ("client".equals(spanKind)) {
            return SpanKind.CLIENT;
        }
        if ("producer".equals(spanKind)) {
            return SpanKind.PRODUCER;
        }
        if ("consumer".equals(spanKind)) {
            return SpanKind.CONSUMER;
        }
        if ("server".equals(spanKind)) {
            return SpanKind.SERVER;
        }
        return SpanKind.INTERNAL;
    }

    /**
     * The span event's parent is the parent tracer's span, or the inbound distributed trace parent for the root.
     */
    private static SpanContext parentSpanContext(String parentId, String traceId) {
        if (parentId == null) {
            return SpanContext.getInvalid();
        }
        return SpanContext.createFromRemoteParent(traceId, parentId, TraceFlags.getSampled(), TraceState.getDefault());
    }

    /**
     * Adds the OpenTelemetry names that LaunchDarkly reads for its HTTP metrics. They are copied from New Relic
     * attributes that already went through the attribute filters, so excluding the New Relic attribute excludes both.
     */
    private static void putOpenTelemetryAttributes(AttributesBuilder attributes, Map<String, Object> agentAttributes, boolean isWebRoot) {
        if (isWebRoot) {
            Object method = agentAttributes.get(AttributeNames.REQUEST_METHOD_PARAMETER_NAME);
            if (method != null) {
                attributes.put(HTTP_REQUEST_METHOD, method.toString());
            }
            Object uri = agentAttributes.get(AttributeNames.REQUEST_URI);
            if (uri != null) {
                attributes.put(HTTP_ROUTE, uri.toString());
            }
            Object statusCode = agentAttributes.get(AttributeNames.HTTP_STATUS_CODE);
            if (statusCode instanceof Number && ((Number) statusCode).longValue() > 0) {
                attributes.put(HTTP_RESPONSE_STATUS_CODE, ((Number) statusCode).longValue());
            }
        }
        Object url = agentAttributes.get(HTTP_URL);
        if (url != null) {
            attributes.put(URL_FULL, url.toString());
        }
    }

    private static List<EventData> toEvents(List<EventOnSpan> spanEvents, long fallbackEpochNanos) {
        List<EventData> events = new ArrayList<>(spanEvents == null ? 1 : spanEvents.size() + 1);
        if (spanEvents != null) {
            for (EventOnSpan spanEvent : spanEvents) {
                AttributesBuilder attributes = Attributes.builder();
                putAll(attributes, spanEvent.getUserAttributesCopy());
                Object timestamp = spanEvent.getIntrinsics().get(TIMESTAMP);
                long epochNanos = timestamp instanceof Number ? TimeUnit.MILLISECONDS.toNanos(((Number) timestamp).longValue()) : fallbackEpochNanos;
                events.add(EventData.create(epochNanos, spanEvent.getName(), attributes.build()));
            }
        }
        return events;
    }

    /**
     * The type and message come from the span event's error attributes, so message stripping and attribute filters
     * apply to them as they do in New Relic.
     */
    private static EventData exceptionEvent(Object errorClass, Object errorMessage, long epochNanos) {
        AttributesBuilder attributes = Attributes.builder().put(EXCEPTION_TYPE, errorClass.toString());
        if (errorMessage != null) {
            attributes.put(EXCEPTION_MESSAGE, errorMessage.toString());
        }
        return EventData.create(epochNanos, EXCEPTION_EVENT_NAME, attributes.build());
    }

    private static void putAll(AttributesBuilder attributes, Map<String, ?> values) {
        if (values == null) {
            return;
        }
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            put(attributes, entry.getKey(), entry.getValue());
        }
    }

    private static void put(AttributesBuilder attributes, String key, Object value) {
        if (key == null || value == null) {
            return;
        }
        if (value instanceof String) {
            attributes.put(key, (String) value);
        } else if (value instanceof Boolean) {
            attributes.put(key, (Boolean) value);
        } else if (value instanceof Double || value instanceof Float) {
            attributes.put(key, ((Number) value).doubleValue());
        } else if (value instanceof Number) {
            attributes.put(key, ((Number) value).longValue());
        } else {
            attributes.put(key, value.toString());
        }
    }

    /**
     * Tracers only have an epoch start time in milliseconds, but a monotonic start time in nanoseconds. Offsetting
     * from the root keeps the nanosecond spacing between spans of the same transaction.
     */
    static final class SpanTiming {
        private final long rootEpochNanos;
        private final long rootStartNanos;

        SpanTiming(Tracer root) {
            this.rootEpochNanos = TimeUnit.MILLISECONDS.toNanos(root.getStartTimeInMillis());
            this.rootStartNanos = root.getStartTime();
        }

        long startEpochNanos(Tracer tracer) {
            return rootEpochNanos + (tracer.getStartTime() - rootStartNanos);
        }
    }
}
