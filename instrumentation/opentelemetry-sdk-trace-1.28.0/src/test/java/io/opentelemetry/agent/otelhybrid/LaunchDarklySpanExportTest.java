/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package io.opentelemetry.agent.otelhybrid;

import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.agent.introspec.SpanEvent;
import com.newrelic.api.agent.DatastoreParameters;
import com.newrelic.api.agent.HttpParameters;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.QueryConverter;
import com.newrelic.api.agent.Trace;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.EventData;
import io.opentelemetry.sdk.trace.data.SpanData;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.net.URI;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "io.opentelemetry" }, configName = "launch_darkly.yml")
public class LaunchDarklySpanExportTest {
    private static final AttributeKey<String> FLAG_KEY = AttributeKey.stringKey("feature_flag.key");
    private static final AttributeKey<String> FLAG_CONTEXT_ID = AttributeKey.stringKey("feature_flag.context.id");
    private static final AttributeKey<String> ENTITY_GUID = AttributeKey.stringKey("nr.entity.guid");
    private static final AttributeKey<String> ENTITY_URL = AttributeKey.stringKey("nr.entity.url");
    private static final String RAW_SQL = "SELECT * FROM users WHERE ssn = '123-45-6789'";
    private static final String OBFUSCATED_SQL = "SELECT * FROM users WHERE ssn = ?";

    // Stands in for the LaunchDarkly observability plugin's provider, which the agent recognizes by this resource attribute.
    private static final CollectingSpanProcessor LAUNCH_DARKLY_SPANS = new CollectingSpanProcessor();
    // Built in the first @Before, once the test agent's services are running: building a tracer is when the agent
    // finds the provider and starts exporting to it, as it does when the plugin starts.
    private static Tracer LAUNCH_DARKLY_TRACER;

    private static boolean sampledAtSpanStart;

    private static final CollectingSpanProcessor OTHER_SPANS = new CollectingSpanProcessor();
    private static final Tracer OTHER_TRACER = SdkTracerProvider.builder().addSpanProcessor(OTHER_SPANS).build().get("other");

    @Before
    public void setUp() {
        if (LAUNCH_DARKLY_TRACER == null) {
            LAUNCH_DARKLY_TRACER = SdkTracerProvider.builder()
                    .setResource(Resource.getDefault().merge(Resource.create(
                            Attributes.of(AttributeKey.stringKey("telemetry.distro.name"), "com.launchdarkly.observability"))))
                    .addSpanProcessor(LAUNCH_DARKLY_SPANS)
                    .build()
                    .get("launchdarkly-client");
        }
        InstrumentationTestRunner.getIntrospector().clear();
        LAUNCH_DARKLY_SPANS.clear();
        OTHER_SPANS.clear();
    }

    @Test
    public void exportsEveryNewRelicSpanAndEachOpenTelemetrySpanOnce() {
        long before = TimeUnit.MILLISECONDS.toNanos(System.currentTimeMillis());
        String traceId = transactionWithFlagEvaluations();
        long after = TimeUnit.MILLISECONDS.toNanos(System.currentTimeMillis() + 1);

        Map<String, ReadableSpan> spans = byName(LAUNCH_DARKLY_SPANS.ended());
        assertEquals("root, child and evaluation span, each once: " + spans.keySet(), 3, LAUNCH_DARKLY_SPANS.ended().size());
        ReadableSpan root = spans.get(rootName("transactionWithFlagEvaluations"));
        ReadableSpan child = spans.get(childName());
        ReadableSpan evaluation = spans.get("LDClient.boolVariation");
        assertNotNull("root span: " + spans.keySet(), root);
        assertNotNull("child span: " + spans.keySet(), child);
        assertNotNull("evaluation span: " + spans.keySet(), evaluation);

        for (ReadableSpan span : spans.values()) {
            assertEquals(traceId, span.getSpanContext().getTraceId());
            assertTrue(span.getName() + " must be sampled, or BatchSpanProcessor drops it", span.getSpanContext().isSampled());
            SpanData data = span.toSpanData();
            assertNotNull(span.getName() + " events", data.getEvents());
            assertNotNull(span.getName() + " links", data.getLinks());
            assertTrue(span.getName() + " starts after the test began", data.getStartEpochNanos() >= before);
            assertTrue(span.getName() + " ends after it starts", data.getEndEpochNanos() >= data.getStartEpochNanos());
            assertTrue(span.getName() + " ends before the test ended", data.getEndEpochNanos() <= after);
        }
        // The test agent never connects, so the New Relic spans have no entity GUID or application link to carry.
        assertNull(root.toSpanData().getAttributes().get(ENTITY_GUID));
        assertNull(root.toSpanData().getAttributes().get(ENTITY_URL));

        assertEquals("newrelic", root.getInstrumentationScopeInfo().getName());
        assertEquals("newrelic", child.getInstrumentationScopeInfo().getName());
        assertEquals("launchdarkly-client", evaluation.getInstrumentationScopeInfo().getName());
        assertEquals(SpanKind.INTERNAL, root.getKind());
        assertEquals(root.getSpanContext().getSpanId(), child.getParentSpanContext().getSpanId());
        assertEquals(root.getSpanContext().getSpanId(), evaluation.getParentSpanContext().getSpanId());

        // Span.current().addEvent on a New Relic tracer must not be lost.
        assertEquals("test-flag", flagEvent(root).getAttributes().get(FLAG_KEY));
        assertEquals("user:test", flagEvent(root).getAttributes().get(FLAG_CONTEXT_ID));
        assertEquals("child-flag", flagEvent(child).getAttributes().get(FLAG_KEY));

        // Same IDs as the New Relic span events.
        Map<String, String> newRelicParents = new HashMap<>();
        for (SpanEvent spanEvent : InstrumentationTestRunner.getIntrospector().getSpanEvents()) {
            newRelicParents.put(spanEvent.getGuid(), spanEvent.parentId());
        }
        for (ReadableSpan span : spans.values()) {
            String spanId = span.getSpanContext().getSpanId();
            assertTrue(span.getName() + " has a New Relic span event", newRelicParents.containsKey(spanId));
            String parentId = span.getParentSpanContext().isValid() ? span.getParentSpanContext().getSpanId() : null;
            assertEquals(span.getName() + " parent", newRelicParents.get(spanId), parentId);
        }
        assertTrue("other providers get no New Relic spans", OTHER_SPANS.ended().isEmpty());
    }

    @Test
    public void recordsTheErrorOnTheSpanWhereItHappened() {
        transactionWithError();

        Map<String, ReadableSpan> spans = byName(LAUNCH_DARKLY_SPANS.ended());
        ReadableSpan root = spans.get(rootName("transactionWithError"));
        assertNotNull("root span: " + spans.keySet(), root);
        assertEquals(StatusCode.ERROR, root.toSpanData().getStatus().getStatusCode());
        EventData exception = null;
        for (EventData event : root.toSpanData().getEvents()) {
            if ("exception".equals(event.getName())) {
                exception = event;
            }
        }
        assertNotNull("exception event", exception);
        assertEquals(IllegalStateException.class.getName(), exception.getAttributes().get(AttributeKey.stringKey("exception.type")));
        assertEquals("flag-guarded code failed", exception.getAttributes().get(AttributeKey.stringKey("exception.message")));
    }

    @Test
    public void externalSpansCarryTheSanitizedUrlAndServerAddress() {
        transactionWithExternal();

        ReadableSpan external = spanNamed("External/example.com/TestHttpLibrary/get");
        assertEquals(SpanKind.CLIENT, external.getKind());
        Attributes attributes = external.toSpanData().getAttributes();
        // New Relic drops the query string, which can hold secrets, and so does the export.
        assertEquals("https://example.com:8443/orders", attributes.get(AttributeKey.stringKey("url.full")));
        assertEquals("https://example.com:8443/orders", attributes.get(AttributeKey.stringKey("http.url")));
        assertEquals("example.com", attributes.get(AttributeKey.stringKey("server.address")));
        assertEquals(Long.valueOf(8443), attributes.get(AttributeKey.longKey("server.port")));
        assertEquals("TestHttpLibrary", attributes.get(AttributeKey.stringKey("component")));
        assertEquals("http", attributes.get(AttributeKey.stringKey("category")));
    }

    @Test
    public void datastoreSpansCarryOnlyTheObfuscatedStatement() {
        transactionWithDatastore();

        ReadableSpan datastore = spanNamed("Datastore/statement/MySQL/users/select");
        assertEquals(SpanKind.CLIENT, datastore.getKind());
        Attributes attributes = datastore.toSpanData().getAttributes();
        // record_sql defaults to obfuscated.
        assertEquals(OBFUSCATED_SQL, attributes.get(AttributeKey.stringKey("db.statement")));
        assertEquals("MySQL", attributes.get(AttributeKey.stringKey("db.system")));
        assertEquals("app", attributes.get(AttributeKey.stringKey("db.instance")));
        assertEquals("db.example.com", attributes.get(AttributeKey.stringKey("server.address")));
        for (AttributeKey<?> key : attributes.asMap().keySet()) {
            assertFalse(key + " holds the raw query", String.valueOf(attributes.get(key)).contains("123-45-6789"));
        }
    }

    @Test
    public void appliesTheSpanEventAttributeFilters() {
        transactionWithFilteredAttributes();

        // launch_darkly.yml excludes secret.* from span events.
        Attributes attributes = spanNamed(childName("filteredWork")).toSpanData().getAttributes();
        assertEquals("shown", attributes.get(AttributeKey.stringKey("visible")));
        assertNull(attributes.get(AttributeKey.stringKey("secret.token")));
        for (SpanEvent spanEvent : InstrumentationTestRunner.getIntrospector().getSpanEvents()) {
            assertFalse("New Relic's span event drops it too", spanEvent.getUserAttributes().containsKey("secret.token"));
        }
    }

    @Test
    public void exportsNothingOutsideATransaction() {
        LAUNCH_DARKLY_TRACER.spanBuilder("LDClient.boolVariation").startSpan().end();
        Span.current().addEvent("feature_flag");

        assertTrue(LAUNCH_DARKLY_SPANS.ended().isEmpty());
        Introspector introspector = InstrumentationTestRunner.getIntrospector();
        assertEquals(0, introspector.getFinishedTransactionCount());
    }

    @Test
    public void bridgesSpansFromOtherProvidersWithoutForcingTheSampledFlag() {
        otherProviderTransaction();

        assertEquals(1, OTHER_SPANS.ended().size());
        ReadableSpan span = OTHER_SPANS.ended().get(0);
        assertEquals("other-span", span.getName());
        // Unchanged behavior: the flag follows New Relic's sampling decision, which a root transaction hasn't made yet.
        assertEquals(sampledAtSpanStart, span.getSpanContext().isSampled());
        // The transaction's own New Relic span still goes to LaunchDarkly; the other provider's span doesn't.
        Set<String> names = new HashSet<>();
        for (ReadableSpan exported : LAUNCH_DARKLY_SPANS.ended()) {
            names.add(exported.getName());
        }
        assertTrue(names.contains(rootName("otherProviderTransaction")));
        assertFalse(names.contains("other-span"));
    }

    @Trace(dispatcher = true)
    private String transactionWithFlagEvaluations() {
        // What the plugin's hook does for each evaluation: a child span, then a feature_flag event on the current span.
        LAUNCH_DARKLY_TRACER.spanBuilder("LDClient.boolVariation").startSpan().end();
        Span.current().addEvent("feature_flag", Attributes.of(FLAG_KEY, "test-flag", FLAG_CONTEXT_ID, "user:test"));
        childWork();
        return NewRelic.getAgent().getTraceMetadata().getTraceId();
    }

    @Trace
    private void childWork() {
        Span.current().addEvent("feature_flag", Attributes.of(FLAG_KEY, "child-flag", FLAG_CONTEXT_ID, "user:test"));
    }

    @Trace(dispatcher = true)
    private void transactionWithError() {
        NewRelic.noticeError(new IllegalStateException("flag-guarded code failed"));
    }

    @Trace(dispatcher = true)
    private void otherProviderTransaction() {
        sampledAtSpanStart = NewRelic.getAgent().getTraceMetadata().isSampled();
        OTHER_TRACER.spanBuilder("other-span").startSpan().end();
    }

    @Trace(dispatcher = true)
    private void transactionWithExternal() {
        callExternal();
    }

    @Trace
    private void callExternal() {
        NewRelic.getAgent().getTracedMethod().reportAsExternal(HttpParameters.library("TestHttpLibrary")
                .uri(URI.create("https://example.com:8443/orders?token=secret"))
                .procedure("get")
                .noInboundHeaders()
                .build());
    }

    @Trace(dispatcher = true)
    private void transactionWithDatastore() {
        query();
    }

    @Trace
    private void query() {
        NewRelic.getAgent().getTracedMethod().reportAsExternal(DatastoreParameters.product("MySQL")
                .collection("users")
                .operation("select")
                .instance("db.example.com", 3306)
                .databaseName("app")
                .slowQuery(RAW_SQL, new QueryConverter<String>() {
                    @Override
                    public String toRawQueryString(String rawQuery) {
                        return rawQuery;
                    }

                    @Override
                    public String toObfuscatedQueryString(String rawQuery) {
                        return OBFUSCATED_SQL;
                    }
                })
                .build());
    }

    @Trace(dispatcher = true)
    private void transactionWithFilteredAttributes() {
        filteredWork();
    }

    @Trace
    private void filteredWork() {
        NewRelic.getAgent().getTracedMethod().addCustomAttribute("visible", "shown");
        NewRelic.getAgent().getTracedMethod().addCustomAttribute("secret.token", "abc123");
    }

    private static String rootName(String method) {
        return "Java/" + LaunchDarklySpanExportTest.class.getName() + "/" + method;
    }

    private static String childName() {
        return childName("childWork");
    }

    private static String childName(String method) {
        return "Custom/" + LaunchDarklySpanExportTest.class.getName() + "/" + method;
    }

    private static ReadableSpan spanNamed(String name) {
        Map<String, ReadableSpan> spans = byName(LAUNCH_DARKLY_SPANS.ended());
        ReadableSpan span = spans.get(name);
        assertNotNull(name + ": " + spans.keySet(), span);
        return span;
    }

    private static Map<String, ReadableSpan> byName(List<ReadableSpan> spans) {
        Map<String, ReadableSpan> byName = new HashMap<>();
        for (ReadableSpan span : spans) {
            byName.put(span.getName(), span);
        }
        return byName;
    }

    private static EventData flagEvent(ReadableSpan span) {
        for (EventData event : span.toSpanData().getEvents()) {
            if ("feature_flag".equals(event.getName())) {
                return event;
            }
        }
        throw new AssertionError("no feature_flag event on " + span.getName() + ": " + span.toSpanData().getEvents());
    }
}
