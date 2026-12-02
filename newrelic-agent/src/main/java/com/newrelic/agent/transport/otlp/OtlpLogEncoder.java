/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.transport.otlp;

import com.google.protobuf.ByteString;
import com.google.protobuf.UnknownFieldSet;
import com.newrelic.agent.bridge.logging.AppLoggingUtils;
import com.newrelic.agent.model.LogEvent;
import io.opentelemetry.proto.collector.logs.v1.ExportLogsServiceRequest;
import io.opentelemetry.proto.common.v1.AnyValue;
import io.opentelemetry.proto.logs.v1.LogRecord;
import io.opentelemetry.proto.logs.v1.ResourceLogs;
import io.opentelemetry.proto.logs.v1.ScopeLogs;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Encodes {@link LogEvent}s as an OTLP {@code ExportLogsServiceRequest} (see opentelemetry/proto/logs/v1/logs.proto).
 * <p>
 * Attributes keep their New Relic names so that logs look the same in New Relic as when they are sent to the collector.
 * Only the attributes that map onto native {@code LogRecord} fields are removed from the attribute list. The exceptions are {@code level}
 * and the {@code otel.scope.*}/{@code otel.library.*} attributes, which are also kept as attributes so that logs keep the attributes they had
 * when sent to the collector.
 */
final class OtlpLogEncoder {

    // SeverityNumber
    static final int SEVERITY_UNSPECIFIED = 0;
    static final int SEVERITY_TRACE = 1;
    static final int SEVERITY_DEBUG = 5;
    static final int SEVERITY_INFO = 9;
    static final int SEVERITY_WARN = 13;
    static final int SEVERITY_ERROR = 17;
    static final int SEVERITY_FATAL = 21;

    private static final String MESSAGE = AppLoggingUtils.MESSAGE.getKey();
    private static final String TIMESTAMP = AppLoggingUtils.TIMESTAMP.getKey();
    private static final String LEVEL = AppLoggingUtils.LEVEL.getKey();

    static final String EVENT_NAME = "event.name";

    // LogRecord.event_name (string, field 12) was added in opentelemetry-proto 1.5.0, but newer releases require protobuf-java 4.x.
    // The pinned 1.0.0-alpha classes don't have it, so it is written as an unknown field, which serializes identically.
    static final int EVENT_NAME_FIELD_NUMBER = 12;

    private static final Set<String> NATIVE_FIELD_ATTRIBUTES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            MESSAGE, TIMESTAMP, AppLoggingUtils.TRACE_ID, AppLoggingUtils.SPAN_ID, EVENT_NAME)));

    // Attributes that must not be dropped before the others when a record has too many: the level, and the scope attributes that are also kept as attributes
    private static final Set<String> PROTECTED_ATTRIBUTES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            LEVEL, OtlpAttributes.OTEL_SCOPE_NAME, OtlpAttributes.OTEL_SCOPE_VERSION, OtlpAttributes.OTEL_LIBRARY_NAME, OtlpAttributes.OTEL_LIBRARY_VERSION)));
    // Attributes the agent adds to log events. Any other attribute comes from the application, such as MDC context data.
    private static final Set<String> AGENT_ATTRIBUTES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            AppLoggingUtils.INSTRUMENTATION.getKey(), AppLoggingUtils.ERROR_MESSAGE.getKey(), AppLoggingUtils.ERROR_CLASS.getKey(),
            AppLoggingUtils.ERROR_STACK.getKey(), AppLoggingUtils.THREAD_NAME.getKey(), AppLoggingUtils.THREAD_ID.getKey(),
            AppLoggingUtils.LOGGER_NAME.getKey(), AppLoggingUtils.LOGGER_FQCN.getKey())));

    // Attributes that the agent puts on every log event and also on the Resource. Sent once on the Resource, they are left off each LogRecord.
    private static final Set<String> RESOURCE_ATTRIBUTES_ON_EVENTS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "entity.guid", "entity.name", "hostname", "host.displayName")));
    private static final String TAGS_PREFIX = "tags.";
    private static final String K8S_PREFIX = "k8s.";

    private OtlpLogEncoder() {
    }

    // Removes the attributes whose value is the same on the Resource. A different value stays, so that an event is never moved to another entity.
    private static void removeRepeatedResourceAttributes(Map<String, Object> attributes, Map<String, ?> resourceAttributes) {
        attributes.entrySet().removeIf(entry -> {
            String key = entry.getKey();
            if (!RESOURCE_ATTRIBUTES_ON_EVENTS.contains(key) && !key.startsWith(TAGS_PREFIX) && !key.startsWith(K8S_PREFIX)) {
                return false;
            }
            Object resourceValue = resourceAttributes.get(key);
            return resourceValue != null && resourceValue.toString().equals(String.valueOf(entry.getValue()));
        });
    }

    // Context attributes are dropped first, then the agent's own attributes, and the protected ones last
    private static int logRecordTier(String key) {
        if (PROTECTED_ATTRIBUTES.contains(key)) {
            return 0;
        }
        return AGENT_ATTRIBUTES.contains(key) ? 1 : 2;
    }

    static byte[] encode(Map<String, ?> resourceAttributes, Collection<? extends LogEvent> events) {
        // Events carrying otel.scope.name/version (or the deprecated otel.library.* aliases) keep that scope; all others get the agent's scope
        Map<List<String>, ScopeLogs.Builder> scopes = new LinkedHashMap<>();
        for (LogEvent event : events) {
            Map<String, Object> attributes = event.getUserAttributesCopy();
            removeRepeatedResourceAttributes(attributes, resourceAttributes);
            String scopeName = firstNonEmpty(attributes, OtlpAttributes.OTEL_SCOPE_NAME, OtlpAttributes.OTEL_LIBRARY_NAME);
            String scopeVersion = firstNonEmpty(attributes, OtlpAttributes.OTEL_SCOPE_VERSION, OtlpAttributes.OTEL_LIBRARY_VERSION);
            // Events with no scope name all share the default scope, whatever version they carry
            List<String> scopeKey = scopeName == null ? Collections.<String>emptyList() : Arrays.asList(scopeName, scopeVersion);
            ScopeLogs.Builder scopeLogs = scopes.get(scopeKey);
            if (scopeLogs == null) {
                scopeLogs = ScopeLogs.newBuilder().setScope(OtlpAttributes.buildScope(scopeName, scopeVersion));
                scopes.put(scopeKey, scopeLogs);
            }
            scopeLogs.addLogRecords(buildLogRecord(attributes));
        }
        ResourceLogs.Builder resourceLogs = ResourceLogs.newBuilder().setResource(OtlpAttributes.buildResource(resourceAttributes));
        for (ScopeLogs.Builder scopeLogs : scopes.values()) {
            resourceLogs.addScopeLogs(scopeLogs);
        }
        return ExportLogsServiceRequest.newBuilder().addResourceLogs(resourceLogs).build().toByteArray();
    }

    // Returns the first value among the keys that isn't null or empty, so that otel.scope.* wins over its otel.library.* alias
    private static String firstNonEmpty(Map<String, Object> attributes, String key, String fallbackKey) {
        String value = nonEmpty(attributes.get(key));
        return value != null ? value : nonEmpty(attributes.get(fallbackKey));
    }

    private static String nonEmpty(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString();
        return text.isEmpty() ? null : text;
    }

    private static LogRecord buildLogRecord(Map<String, Object> attributes) {
        // The timestamp attribute is the LogEvent's only time, so it is written to both time fields.
        // If it is missing or invalid, the time of encoding is used for both.
        long encodeTimeNanos = TimeUnit.MILLISECONDS.toNanos(System.currentTimeMillis());
        long timeNanos = toEpochNanos(attributes.get(TIMESTAMP), encodeTimeNanos);

        LogRecord.Builder builder = LogRecord.newBuilder()
                .setTimeUnixNano(timeNanos)
                .setObservedTimeUnixNano(timeNanos);

        Object level = attributes.get(LEVEL);
        if (level != null) {
            String levelText = level.toString();
            int severityNumber = toSeverityNumber(levelText);
            if (severityNumber != SEVERITY_UNSPECIFIED) {
                builder.setSeverityNumberValue(severityNumber);
            }
            builder.setSeverityText(OtlpAttributes.sanitize(levelText));
        }

        Object message = attributes.get(MESSAGE);
        AnyValue body = message == null ? null : OtlpAttributes.buildAnyValue(message);
        if (body != null) {
            builder.setBody(body);
        }

        builder.addAllAttributes(OtlpAttributes.limit(OtlpAttributes.buildAttributes(attributes, NATIVE_FIELD_ATTRIBUTES),
                OtlpAttributes.MAX_LOG_RECORD_ATTRIBUTES, OtlpLogEncoder::logRecordTier));

        ByteString traceId = toIdBytes(attributes.get(AppLoggingUtils.TRACE_ID), OtlpAttributes.TRACE_ID_BYTES);
        if (traceId != null) {
            builder.setTraceId(traceId);
        }
        ByteString spanId = toIdBytes(attributes.get(AppLoggingUtils.SPAN_ID), OtlpAttributes.SPAN_ID_BYTES);
        if (spanId != null) {
            builder.setSpanId(spanId);
        }

        Object eventName = attributes.get(EVENT_NAME);
        if (eventName != null && !eventName.toString().isEmpty()) {
            builder.setUnknownFields(UnknownFieldSet.newBuilder()
                    .addField(EVENT_NAME_FIELD_NUMBER, UnknownFieldSet.Field.newBuilder()
                            .addLengthDelimited(ByteString.copyFromUtf8(OtlpAttributes.sanitize(eventName.toString())))
                            .build())
                    .build());
        }

        return builder.build();
    }

    static long toEpochNanos(Object timestamp, long defaultNanos) {
        if (!(timestamp instanceof Number)) {
            return defaultNanos;
        }
        long value = ((Number) timestamp).longValue();
        if (value <= 0) {
            return defaultNanos;
        }
        return TimeUnit.MILLISECONDS.toNanos(value);
    }

    private static final Map<String, Integer> SEVERITY_NUMBERS = buildSeverityNumbers();

    private static Map<String, Integer> buildSeverityNumbers() {
        Map<String, Integer> numbers = new HashMap<>();
        putSeverity(numbers, SEVERITY_TRACE, "TRACE", "VERBOSE", "SILLY", "FINEST", "FINER");
        putSeverity(numbers, SEVERITY_DEBUG, "DEBUG", "FINE", "CONFIG");
        putSeverity(numbers, SEVERITY_INFO, "INFO", "INFORMATION", "INFORMATIONAL", "HTTP");
        putSeverity(numbers, SEVERITY_WARN, "WARN", "WARNING");
        putSeverity(numbers, SEVERITY_ERROR, "ERROR", "SEVERE");
        putSeverity(numbers, SEVERITY_FATAL, "FATAL", "CRITICAL", "ALERT", "EMERGENCY", "PANIC", "DPANIC");
        // The textual forms of the other OTel SeverityNumbers, which is how logs from the OpenTelemetry bridge carry their level
        putSeverity(numbers, 2, "TRACE2");
        putSeverity(numbers, 3, "TRACE3");
        putSeverity(numbers, 4, "TRACE4");
        putSeverity(numbers, 6, "DEBUG2");
        putSeverity(numbers, 7, "DEBUG3");
        putSeverity(numbers, 8, "DEBUG4");
        putSeverity(numbers, 10, "INFO2", "NOTICE");
        putSeverity(numbers, 11, "INFO3");
        putSeverity(numbers, 12, "INFO4");
        putSeverity(numbers, 14, "WARN2");
        putSeverity(numbers, 15, "WARN3");
        putSeverity(numbers, 16, "WARN4");
        putSeverity(numbers, 18, "ERROR2");
        putSeverity(numbers, 19, "ERROR3");
        putSeverity(numbers, 20, "ERROR4");
        putSeverity(numbers, 22, "FATAL2");
        putSeverity(numbers, 23, "FATAL3");
        putSeverity(numbers, 24, "FATAL4");
        return Collections.unmodifiableMap(numbers);
    }

    private static void putSeverity(Map<String, Integer> numbers, int severityNumber, String... levelNames) {
        for (String levelName : levelNames) {
            numbers.put(levelName, severityNumber);
        }
    }

    /**
     * Maps log level names, compared case-insensitively, to OTLP severity numbers: the levels of the logging frameworks the agent
     * instruments (log4j, logback, JUL, JBoss logging) and the textual forms of the OTel SeverityNumbers that the OpenTelemetry bridge records.
     *
     * @return the severity number, or {@link #SEVERITY_UNSPECIFIED} if the level name isn't recognized
     */
    static int toSeverityNumber(String level) {
        Integer severityNumber = SEVERITY_NUMBERS.get(level.toUpperCase(Locale.ROOT));
        return severityNumber == null ? SEVERITY_UNSPECIFIED : severityNumber;
    }

    private static ByteString toIdBytes(Object id, int byteLength) {
        if (!(id instanceof String)) {
            return null;
        }
        byte[] bytes = OtlpAttributes.hexToBytes((String) id, byteLength);
        return bytes == null ? null : ByteString.copyFrom(bytes);
    }
}
