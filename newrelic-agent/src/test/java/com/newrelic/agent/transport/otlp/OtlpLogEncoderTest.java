/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.transport.otlp;

import com.google.protobuf.ByteString;
import com.newrelic.agent.model.LogEvent;
import io.opentelemetry.proto.collector.logs.v1.ExportLogsServiceRequest;
import io.opentelemetry.proto.logs.v1.LogRecord;
import io.opentelemetry.proto.logs.v1.ResourceLogs;
import io.opentelemetry.proto.logs.v1.ScopeLogs;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OtlpLogEncoderTest {

    private static final String TRACE_ID = "0af7651916cd43dd8448eb211c80319c";
    private static final String SPAN_ID = "b7ad6b7169203331";

    @Test
    public void encodesLogRecordFields() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("message", "Order 42 shipped");
        attributes.put("timestamp", 1_700_000_000_123L);
        attributes.put("level", "WARN");
        attributes.put("trace.id", TRACE_ID);
        attributes.put("span.id", SPAN_ID);
        attributes.put("entity.guid", "MTIzNDU2fEFQTXxBUFBMSUNBVElPTnwxMjM0");
        attributes.put("entity.name", "My App");
        attributes.put("hostname", "host-1");
        attributes.put("thread.id", 17L);
        attributes.put("thread.name", "main");
        attributes.put("logger.name", "com.example.Orders");
        attributes.put("context.orderId", "42");
        attributes.put("tags.env", "prod");
        LogEvent event = new LogEvent(attributes, 1.0f);

        Map<String, Object> resource = new HashMap<>();
        resource.put("service.name", "My App");
        resource.put("entity.guid", "MTIzNDU2fEFQTXxBUFBMSUNBVElPTnwxMjM0");

        ExportLogsServiceRequest request = ExportLogsServiceRequest.parseFrom(
                OtlpLogEncoder.encode(resource, Collections.singletonList(event)));

        assertEquals(1, request.getResourceLogsCount());
        ResourceLogs resourceLogs = request.getResourceLogs(0);
        assertEquals(resource, OtlpTestUtil.toMap(resourceLogs.getResource().getAttributesList()));
        assertEquals(1, resourceLogs.getScopeLogsCount());
        ScopeLogs scopeLogs = resourceLogs.getScopeLogs(0);
        assertEquals(OtlpAttributes.SCOPE_NAME, scopeLogs.getScope().getName());
        assertEquals(1, scopeLogs.getLogRecordsCount());

        LogRecord record = scopeLogs.getLogRecords(0);
        assertEquals(TimeUnit.MILLISECONDS.toNanos(1_700_000_000_123L), record.getTimeUnixNano());
        assertEquals(record.getTimeUnixNano(), record.getObservedTimeUnixNano());
        assertEquals(OtlpLogEncoder.SEVERITY_WARN, record.getSeverityNumberValue());
        assertEquals("WARN", record.getSeverityText());
        assertEquals("Order 42 shipped", record.getBody().getStringValue());
        assertEquals(TRACE_ID, OtlpTestUtil.toHex(record.getTraceId()));
        assertEquals(SPAN_ID, OtlpTestUtil.toHex(record.getSpanId()));

        Map<String, Object> expectedAttributes = new HashMap<>(attributes);
        expectedAttributes.remove("message");
        expectedAttributes.remove("timestamp");
        expectedAttributes.remove("trace.id");
        expectedAttributes.remove("span.id");
        // entity.guid is also on the Resource with the same value, so it isn't repeated on the record
        expectedAttributes.remove("entity.guid");
        assertEquals(expectedAttributes, OtlpTestUtil.toMap(record.getAttributesList()));
    }

    @Test
    public void groupsByOtelScopeAndFallsBackToLibraryAttributes() throws Exception {
        Map<String, Object> scoped = new HashMap<>();
        scoped.put("message", "scoped");
        scoped.put("otel.scope.name", "scope-lib");
        scoped.put("otel.scope.version", "1.2.3");
        scoped.put("otel.library.name", "scope-lib");
        scoped.put("otel.library.version", "1.2.3");
        Map<String, Object> legacy = new HashMap<>();
        legacy.put("message", "legacy");
        legacy.put("otel.library.name", "legacy-lib");
        legacy.put("otel.library.version", "0.9");
        Map<String, Object> plain = new HashMap<>();
        plain.put("message", "plain");

        ExportLogsServiceRequest request = ExportLogsServiceRequest.parseFrom(OtlpLogEncoder.encode(
                Collections.<String, Object>emptyMap(),
                Arrays.asList(new LogEvent(scoped, 1.0f), new LogEvent(legacy, 1.0f), new LogEvent(plain, 1.0f))));

        ResourceLogs resourceLogs = request.getResourceLogs(0);
        assertEquals(3, resourceLogs.getScopeLogsCount());
        assertEquals("scope-lib", resourceLogs.getScopeLogs(0).getScope().getName());
        assertEquals("1.2.3", resourceLogs.getScopeLogs(0).getScope().getVersion());
        assertEquals("legacy-lib", resourceLogs.getScopeLogs(1).getScope().getName());
        assertEquals("0.9", resourceLogs.getScopeLogs(1).getScope().getVersion());
        assertEquals(OtlpAttributes.SCOPE_NAME, resourceLogs.getScopeLogs(2).getScope().getName());
        // The scope attributes also stay on the log record, so logs keep the attributes they had when sent to the collector
        Map<String, Object> scopedAttributes = OtlpTestUtil.toMap(resourceLogs.getScopeLogs(0).getLogRecords(0).getAttributesList());
        assertEquals(4, scopedAttributes.size());
        assertEquals("scope-lib", scopedAttributes.get("otel.scope.name"));
        assertEquals("1.2.3", scopedAttributes.get("otel.scope.version"));
        assertEquals("scope-lib", scopedAttributes.get("otel.library.name"));
        assertEquals("1.2.3", scopedAttributes.get("otel.library.version"));
        Map<String, Object> legacyAttributes = OtlpTestUtil.toMap(resourceLogs.getScopeLogs(1).getLogRecords(0).getAttributesList());
        assertEquals(2, legacyAttributes.size());
        assertEquals("legacy-lib", legacyAttributes.get("otel.library.name"));
        assertEquals("0.9", legacyAttributes.get("otel.library.version"));
        assertTrue(resourceLogs.getScopeLogs(2).getLogRecords(0).getAttributesList().isEmpty());
    }

    @Test
    public void encodesMultipleLogsInOneScope() throws Exception {
        LogEvent first = new LogEvent(Collections.<String, Object>singletonMap("message", "first"), 1.0f);
        LogEvent second = new LogEvent(Collections.<String, Object>singletonMap("message", "second"), 1.0f);

        ExportLogsServiceRequest request = ExportLogsServiceRequest.parseFrom(
                OtlpLogEncoder.encode(Collections.<String, Object>emptyMap(), Arrays.asList(first, second)));

        ScopeLogs scopeLogs = request.getResourceLogs(0).getScopeLogs(0);
        assertEquals(2, scopeLogs.getLogRecordsCount());
        assertEquals("first", scopeLogs.getLogRecords(0).getBody().getStringValue());
        assertEquals("second", scopeLogs.getLogRecords(1).getBody().getStringValue());
    }

    @Test
    public void minimalLogUsesEncodeTimeAndOmitsMissingFields() throws Exception {
        LogEvent event = new LogEvent(Collections.<String, Object>emptyMap(), 1.0f);
        long beforeNanos = TimeUnit.MILLISECONDS.toNanos(System.currentTimeMillis());

        LogRecord record = ExportLogsServiceRequest.parseFrom(
                        OtlpLogEncoder.encode(Collections.<String, Object>emptyMap(), Collections.singletonList(event)))
                .getResourceLogs(0).getScopeLogs(0).getLogRecords(0);

        long afterNanos = TimeUnit.MILLISECONDS.toNanos(System.currentTimeMillis());
        assertEquals(record.getObservedTimeUnixNano(), record.getTimeUnixNano());
        assertTrue(record.getTimeUnixNano() >= beforeNanos && record.getTimeUnixNano() <= afterNanos);
        assertFalse(record.hasBody());
        assertEquals("", record.getSeverityText());
        assertEquals(0, record.getSeverityNumberValue());
        assertTrue(record.getTraceId().isEmpty());
        assertTrue(record.getSpanId().isEmpty());
        assertEquals(0, record.getAttributesCount());
    }

    @Test
    public void invalidIdsAreOmittedAndKeptOutOfAttributes() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("trace.id", "not-a-trace-id");
        attributes.put("span.id", "");
        LogEvent event = new LogEvent(attributes, 1.0f);

        LogRecord record = ExportLogsServiceRequest.parseFrom(
                        OtlpLogEncoder.encode(Collections.<String, Object>emptyMap(), Collections.singletonList(event)))
                .getResourceLogs(0).getScopeLogs(0).getLogRecords(0);

        assertTrue(record.getTraceId().isEmpty());
        assertTrue(record.getSpanId().isEmpty());
        assertEquals(0, record.getAttributesCount());
    }

    @Test
    public void eventNameIsWrittenAsLogRecordField() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("message", "Order 42 shipped");
        attributes.put("event.name", "order.shipped");
        LogEvent event = new LogEvent(attributes, 1.0f);

        LogRecord record = encodeSingle(event);

        assertEquals(Collections.singletonList(ByteString.copyFromUtf8("order.shipped")),
                record.getUnknownFields().getField(OtlpLogEncoder.EVENT_NAME_FIELD_NUMBER).getLengthDelimitedList());
        assertEquals(0, record.getAttributesCount());
    }

    @Test
    public void eventNameIsOmittedWhenMissingOrEmpty() throws Exception {
        assertFalse(encodeSingle(new LogEvent(Collections.<String, Object>emptyMap(), 1.0f))
                .getUnknownFields().hasField(OtlpLogEncoder.EVENT_NAME_FIELD_NUMBER));

        LogRecord emptyName = encodeSingle(new LogEvent(Collections.<String, Object>singletonMap("event.name", ""), 1.0f));
        assertFalse(emptyName.getUnknownFields().hasField(OtlpLogEncoder.EVENT_NAME_FIELD_NUMBER));
        assertEquals(0, emptyName.getAttributesCount());
    }

    @Test
    public void nonStringEventNameIsConvertedToString() throws Exception {
        LogRecord record = encodeSingle(new LogEvent(Collections.<String, Object>singletonMap("event.name", 7L), 1.0f));

        assertEquals(Collections.singletonList(ByteString.copyFromUtf8("7")),
                record.getUnknownFields().getField(OtlpLogEncoder.EVENT_NAME_FIELD_NUMBER).getLengthDelimitedList());
    }

    private static LogRecord encodeSingle(LogEvent event) throws Exception {
        return ExportLogsServiceRequest.parseFrom(
                        OtlpLogEncoder.encode(Collections.<String, Object>emptyMap(), Collections.singletonList(event)))
                .getResourceLogs(0).getScopeLogs(0).getLogRecords(0);
    }

    @Test
    public void emptyCollectionProducesValidRequest() throws Exception {
        ExportLogsServiceRequest request = ExportLogsServiceRequest.parseFrom(
                OtlpLogEncoder.encode(Collections.<String, Object>emptyMap(), Collections.<LogEvent>emptyList()));
        assertEquals(1, request.getResourceLogsCount());
        assertEquals(0, request.getResourceLogs(0).getScopeLogsCount());
    }

    @Test
    public void toEpochNanosConvertsMillisAndHandlesInvalidValues() {
        assertEquals(1_700_000_000_123_000_000L, OtlpLogEncoder.toEpochNanos(1_700_000_000_123L, 5));
        assertEquals(5, OtlpLogEncoder.toEpochNanos(null, 5));
        assertEquals(5, OtlpLogEncoder.toEpochNanos("1700000000123", 5));
        assertEquals(5, OtlpLogEncoder.toEpochNanos(0L, 5));
    }

    @Test
    public void toSeverityNumberMapsFrameworkLevels() {
        assertEquals(OtlpLogEncoder.SEVERITY_TRACE, OtlpLogEncoder.toSeverityNumber("FINEST"));
        assertEquals(OtlpLogEncoder.SEVERITY_TRACE, OtlpLogEncoder.toSeverityNumber("trace"));
        assertEquals(OtlpLogEncoder.SEVERITY_DEBUG, OtlpLogEncoder.toSeverityNumber("FINE"));
        assertEquals(OtlpLogEncoder.SEVERITY_DEBUG, OtlpLogEncoder.toSeverityNumber("CONFIG"));
        assertEquals(OtlpLogEncoder.SEVERITY_INFO, OtlpLogEncoder.toSeverityNumber("INFO"));
        assertEquals(OtlpLogEncoder.SEVERITY_WARN, OtlpLogEncoder.toSeverityNumber("WARNING"));
        assertEquals(OtlpLogEncoder.SEVERITY_ERROR, OtlpLogEncoder.toSeverityNumber("SEVERE"));
        assertEquals(OtlpLogEncoder.SEVERITY_FATAL, OtlpLogEncoder.toSeverityNumber("FATAL"));
        assertEquals(OtlpLogEncoder.SEVERITY_UNSPECIFIED, OtlpLogEncoder.toSeverityNumber("UNKNOWN"));
    }

    @Test
    public void toSeverityNumberMapsEveryNameInTheSpecTables() {
        Object[][] expected = {
                { 1, "TRACE", "VERBOSE", "SILLY", "FINEST", "FINER" },
                { 5, "DEBUG", "FINE", "CONFIG" },
                { 9, "INFO", "INFORMATION", "INFORMATIONAL", "HTTP" },
                { 13, "WARN", "WARNING" },
                { 17, "ERROR", "SEVERE" },
                { 21, "FATAL", "CRITICAL", "ALERT", "EMERGENCY", "PANIC", "DPANIC" },
                { 2, "TRACE2" }, { 3, "TRACE3" }, { 4, "TRACE4" },
                { 6, "DEBUG2" }, { 7, "DEBUG3" }, { 8, "DEBUG4" },
                { 10, "INFO2", "NOTICE" }, { 11, "INFO3" }, { 12, "INFO4" },
                { 14, "WARN2" }, { 15, "WARN3" }, { 16, "WARN4" },
                { 18, "ERROR2" }, { 19, "ERROR3" }, { 20, "ERROR4" },
                { 22, "FATAL2" }, { 23, "FATAL3" }, { 24, "FATAL4" },
        };
        for (Object[] row : expected) {
            for (int i = 1; i < row.length; i++) {
                assertEquals((String) row[i], (int) (Integer) row[0], OtlpLogEncoder.toSeverityNumber((String) row[i]));
            }
        }
        assertEquals(13, OtlpLogEncoder.toSeverityNumber("warning"));
        for (String unrecognized : new String[] { "UNKNOWN", "NONE", "OFF", "ALL", "NOTSET", "banana" }) {
            assertEquals(unrecognized, OtlpLogEncoder.SEVERITY_UNSPECIFIED, OtlpLogEncoder.toSeverityNumber(unrecognized));
        }
    }

    private static LogRecord encodeOne(Map<String, Object> attributes) throws Exception {
        LogEvent event = new LogEvent(attributes, 1.0f);
        return ExportLogsServiceRequest.parseFrom(OtlpLogEncoder.encode(Collections.<String, Object>emptyMap(), Collections.singletonList(event)))
                .getResourceLogs(0).getScopeLogs(0).getLogRecords(0);
    }

    @Test
    public void attributesThatAreOnTheResourceAreNotRepeatedOnTheLogRecord() throws Exception {
        Map<String, Object> resource = new HashMap<>();
        resource.put("entity.guid", "guid-1");
        resource.put("entity.name", "My App");
        resource.put("hostname", "my-host");
        resource.put("host.displayName", "display");
        resource.put("tags.env", "prod");
        resource.put("k8s.podName", "pod-1");
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("message", "hello");
        attributes.put("k8s.podName", "pod-1");
        attributes.put("entity.guid", "guid-1");
        attributes.put("entity.name", "My App");
        attributes.put("hostname", "my-host");
        attributes.put("tags.env", "prod");
        attributes.put("kubernetes.pod", "pod-1");
        attributes.put("custom", "value");

        ExportLogsServiceRequest request = ExportLogsServiceRequest.parseFrom(
                OtlpLogEncoder.encode(resource, Collections.singletonList(new LogEvent(attributes, 1.0f))));

        Map<String, Object> resourceResult = OtlpTestUtil.toMap(request.getResourceLogs(0).getResource().getAttributesList());
        assertEquals("guid-1", resourceResult.get("entity.guid"));
        assertEquals("My App", resourceResult.get("entity.name"));
        assertEquals("my-host", resourceResult.get("hostname"));
        assertEquals("display", resourceResult.get("host.displayName"));
        assertEquals("prod", resourceResult.get("tags.env"));
        assertEquals("pod-1", resourceResult.get("k8s.podName"));
        Map<String, Object> recordResult = OtlpTestUtil.toMap(request.getResourceLogs(0).getScopeLogs(0).getLogRecords(0).getAttributesList());
        assertEquals(new HashSet<>(Arrays.asList("kubernetes.pod", "custom")), recordResult.keySet());
    }

    @Test
    public void anAttributeWithADifferentValueThanTheResourceStaysOnTheLogRecord() throws Exception {
        Map<String, Object> resource = new HashMap<>();
        resource.put("entity.name", "Default App");
        resource.put("tags.env", "prod");
        resource.put("k8s.podName", "pod-1");
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("message", "hello");
        attributes.put("k8s.podName", "pod-2");
        attributes.put("entity.name", "Other App");
        attributes.put("tags.env", "prod");
        attributes.put("hostname", "my-host");

        ExportLogsServiceRequest request = ExportLogsServiceRequest.parseFrom(
                OtlpLogEncoder.encode(resource, Collections.singletonList(new LogEvent(attributes, 1.0f))));

        Map<String, Object> recordResult = OtlpTestUtil.toMap(request.getResourceLogs(0).getScopeLogs(0).getLogRecords(0).getAttributesList());
        // entity.name differs, and hostname isn't on the Resource at all, so both stay. tags.env is the same, so it goes.
        assertEquals("Other App", recordResult.get("entity.name"));
        assertEquals("my-host", recordResult.get("hostname"));
        assertFalse(recordResult.containsKey("tags.env"));
        assertEquals("pod-2", recordResult.get("k8s.podName"));
    }

    @Test
    public void longBodyAndAttributeValuesAreSentInFull() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("message", new String(new char[5000]).replace('\0', 'm'));
        attributes.put("long.attr", new String(new char[5000]).replace('\0', 'v'));
        attributes.put("exact.attr", new String(new char[4094]).replace('\0', 'e'));

        LogRecord record = encodeOne(attributes);

        assertEquals(5000, record.getBody().getStringValue().length());
        Map<String, Object> result = OtlpTestUtil.toMap(record.getAttributesList());
        assertEquals(5000, ((String) result.get("long.attr")).length());
        assertEquals(4094, ((String) result.get("exact.attr")).length());
    }

    @Test
    public void recordsOver128AttributesDropContextAttributesFirstAndKeepLevelAndScope() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("level", "INFO");
        attributes.put("otel.scope.name", "scope");
        attributes.put("otel.library.name", "scope");
        attributes.put("thread.name", "main");
        for (int i = 0; i < 140; i++) {
            attributes.put(String.format("context.key%03d", i), "v");
        }

        LogRecord record = encodeOne(attributes);

        Map<String, Object> result = OtlpTestUtil.toMap(record.getAttributesList());
        assertEquals(128, result.size());
        assertTrue(result.containsKey("level"));
        assertTrue(result.containsKey("otel.scope.name"));
        assertTrue(result.containsKey("otel.library.name"));
        assertTrue(result.containsKey("thread.name"));
        assertTrue(result.containsKey("context.key000"));
        assertFalse(result.containsKey("context.key139"));
    }

    @Test
    public void attributeKeysOver255CharactersAreDropped() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(new String(new char[256]).replace('\0', 'k'), "dropped");
        attributes.put(new String(new char[255]).replace('\0', 'k'), "kept");

        Map<String, Object> result = OtlpTestUtil.toMap(encodeOne(attributes).getAttributesList());

        assertEquals(1, result.size());
        assertEquals("kept", result.values().iterator().next());
    }

    private static List<ScopeLogs> encodeScopes(List<Map<String, Object>> events) throws Exception {
        List<LogEvent> logEvents = new ArrayList<>();
        for (Map<String, Object> attributes : events) {
            logEvents.add(new LogEvent(attributes, 1.0f));
        }
        return ExportLogsServiceRequest.parseFrom(OtlpLogEncoder.encode(Collections.<String, Object>emptyMap(), logEvents))
                .getResourceLogs(0).getScopeLogsList();
    }

    private static Map<String, Object> scopeAttributes(String name, String version, String libraryName) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("message", "m");
        if (name != null) {
            attributes.put("otel.scope.name", name);
        }
        if (version != null) {
            attributes.put("otel.scope.version", version);
        }
        if (libraryName != null) {
            attributes.put("otel.library.name", libraryName);
        }
        return attributes;
    }

    @Test
    public void emptyScopeNameFallsBackToTheLibraryName() throws Exception {
        List<ScopeLogs> scopes = encodeScopes(Collections.singletonList(scopeAttributes("", "1.0", "library")));

        assertEquals(1, scopes.size());
        assertEquals("library", scopes.get(0).getScope().getName());
    }

    @Test
    public void emptyScopeAndLibraryNamesUseTheDefaultScope() throws Exception {
        List<ScopeLogs> scopes = encodeScopes(Collections.singletonList(scopeAttributes("", "1.0", "")));

        assertEquals(1, scopes.size());
        assertEquals(OtlpAttributes.SCOPE_NAME, scopes.get(0).getScope().getName());
    }

    @Test
    public void eventsWithoutAScopeNameShareTheDefaultScopeWhateverTheirVersion() throws Exception {
        List<ScopeLogs> scopes = encodeScopes(Arrays.asList(
                scopeAttributes(null, "1.0", null), scopeAttributes(null, "2.0", null), scopeAttributes(null, null, null)));

        assertEquals(1, scopes.size());
        assertEquals(OtlpAttributes.SCOPE_NAME, scopes.get(0).getScope().getName());
        assertEquals(3, scopes.get(0).getLogRecordsCount());
    }

    @Test
    public void scopeNameWithoutAVersionLeavesTheVersionUnset() throws Exception {
        List<ScopeLogs> scopes = encodeScopes(Arrays.asList(scopeAttributes("lib", null, null), scopeAttributes("lib", "", null)));

        assertEquals(1, scopes.size());
        assertEquals("lib", scopes.get(0).getScope().getName());
        assertEquals("", scopes.get(0).getScope().getVersion());
        assertEquals(2, scopes.get(0).getLogRecordsCount());
    }

    @Test
    public void lonelySurrogatesInTheBodyLevelAndEventNameAreReplaced() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("message", "m\uD800sg");
        attributes.put("level", "IN\uDC00FO");
        attributes.put("event.name", "ev\uD800ent");

        byte[] bytes = OtlpLogEncoder.encode(Collections.<String, Object>emptyMap(),
                Collections.singletonList(new LogEvent(attributes, 1.0f)));
        LogRecord record = ExportLogsServiceRequest.parseFrom(bytes).getResourceLogs(0).getScopeLogs(0).getLogRecords(0);

        assertEquals("m\uFFFDsg", record.getBody().getStringValue());
        assertEquals("IN\uFFFDFO", record.getSeverityText());
        assertFalse(new String(bytes, java.nio.charset.StandardCharsets.UTF_8).contains("?"));
        // event_name is field 12, tag byte 0x62, written as an unknown field by the pinned classes
        assertTrue(new String(bytes, java.nio.charset.StandardCharsets.UTF_8).contains("ev\uFFFDent"));
    }
}
