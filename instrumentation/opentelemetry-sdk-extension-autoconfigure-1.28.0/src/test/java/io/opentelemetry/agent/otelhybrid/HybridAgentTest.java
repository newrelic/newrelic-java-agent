/*
 *
 *  * Copyright 2025 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package io.opentelemetry.agent.otelhybrid;

import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.agent.model.LogEvent;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Trace;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.logs.LogRecordBuilder;
import io.opentelemetry.api.logs.Logger;
import io.opentelemetry.api.logs.LoggerBuilder;
import io.opentelemetry.api.logs.Severity;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.logs.LogRecordProcessor;
import io.opentelemetry.sdk.logs.ReadWriteLogRecord;
import io.opentelemetry.sdk.logs.SdkLoggerProvider;
import io.opentelemetry.sdk.logs.data.LogRecordData;
import io.opentelemetry.sdk.resources.Resource;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static io.opentelemetry.sdk.logs.NRLogRecord.OTEL_LIBRARY_NAME;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "io.opentelemetry" }, configName = "distributed_tracing.yml")
public class HybridAgentTest {
    private static final List<ReadWriteLogRecord> EMITTED_LOG_RECORDS = new ArrayList<>();

    private static final LogRecordProcessor LOG_RECORD_PROCESSOR = new LogRecordProcessor() {
        @Override
        public void onEmit(Context context, ReadWriteLogRecord logRecord) {
            EMITTED_LOG_RECORDS.add(logRecord);
        }

        @Override
        public CompletableResultCode shutdown() {
            return LogRecordProcessor.super.shutdown();
        }

        @Override
        public CompletableResultCode forceFlush() {
            return LogRecordProcessor.super.forceFlush();
        }

        @Override
        public void close() {
            LogRecordProcessor.super.close();
        }
    };

    private static final Attributes LOG_ATTRIBUTES = Attributes.builder()
            .put("service.name", NewRelic.getAgent().getConfig().getValue("app_name", "unknown"))
            .put("service.version", "4.5.1")
            .put("environment", "production")
            .build();

    private static final Resource CUSTOM_RESOURCE = Resource.create(LOG_ATTRIBUTES);

    private static final SdkLoggerProvider SDK_LOGGER_PROVIDER = SdkLoggerProvider.builder().addLogRecordProcessor(LOG_RECORD_PROCESSOR).setResource(
            CUSTOM_RESOURCE).build();

    private static final String INSTRUMENTATION_SCOPE_NAME = "test";

    private static final LoggerBuilder LOGGER_BUILDER = SDK_LOGGER_PROVIDER
            .loggerBuilder(INSTRUMENTATION_SCOPE_NAME)
            .setInstrumentationVersion("1.0.0")
            .setSchemaUrl("https://opentelemetry.io/schemas/1.0.0");

    private static final Logger LOGGER = LOGGER_BUILDER.build();

    // OpenTelemetry Log API will create a LogEvent associated with a transaction
    @Test
    public void testOtelLogRecordInTxn() {
        Map<String, String> linkingMetadata = emitOtelLogRecordInTxn(null);

        Introspector introspector = InstrumentationTestRunner.getIntrospector();
        Collection<LogEvent> logEvents = introspector.getLogEvents();
        assertFalse(logEvents.isEmpty());
        assertFalse(EMITTED_LOG_RECORDS.isEmpty());
        assertEquals(EMITTED_LOG_RECORDS.size(), logEvents.size());

        LogEvent logEvent = logEvents.iterator().next();
        assertEquals(INSTRUMENTATION_SCOPE_NAME, logEvent.getUserAttributesCopy().get(OTEL_LIBRARY_NAME.getKey()));

        ReadWriteLogRecord readWriteLogRecord = EMITTED_LOG_RECORDS.get(0);
        LogRecordData logRecordData = readWriteLogRecord.toLogRecordData();
        SpanContext spanContext = logRecordData.getSpanContext();

        // The trace.id and span.id from the linking metadata
        // should be the same as what is on the SpanContext.
        assertEquals(spanContext.getTraceId(), linkingMetadata.get("trace.id"));
        assertEquals(spanContext.getSpanId(), linkingMetadata.get("span.id"));

        introspector.clearLogEvents();
    }

    // OpenTelemetry Log API will create a LogEvent outside a transaction
    @Test
    public void testOtelLogRecordNoTxn() {
        Map<String, String> linkingMetadata = emitOtelLogRecordNoTxn(null);

        Introspector introspector = InstrumentationTestRunner.getIntrospector();
        Collection<LogEvent> logEvents = introspector.getLogEvents();
        assertFalse(logEvents.isEmpty());
        assertEquals(1, logEvents.size());

        LogEvent logEvent = logEvents.iterator().next();
        assertEquals(INSTRUMENTATION_SCOPE_NAME, logEvent.getUserAttributesCopy().get(OTEL_LIBRARY_NAME.getKey()));

        ReadWriteLogRecord readWriteLogRecord = EMITTED_LOG_RECORDS.get(0);
        LogRecordData logRecordData = readWriteLogRecord.toLogRecordData();
        SpanContext spanContext = logRecordData.getSpanContext();

        // The trace.id and span.id from the linking metadata should be empty
        // strings, while the SpanContext should be represented by all zeros.
        assertNotEquals(spanContext.getTraceId(), linkingMetadata.get("trace.id"));
        assertNotEquals(spanContext.getSpanId(), linkingMetadata.get("span.id"));

        introspector.clearLogEvents();
    }

    @Trace
    static Map<String, String> emitOtelLogRecordNoTxn(Span span) {
        emitOtelLogRecord(span);
        return NewRelic.getAgent().getLinkingMetadata();
    }

    @Trace(dispatcher = true)
    static Map<String, String> emitOtelLogRecordInTxn(Span span) {
        emitOtelLogRecord(span);
        return NewRelic.getAgent().getLinkingMetadata();
    }

    static void emitOtelLogRecord(Span span) {
        // create LogRecordBuilder
        LogRecordBuilder logRecordBuilder = LOGGER.logRecordBuilder();

        // build a LogRecord
        Instant now = Instant.now();
        logRecordBuilder
                .setBody("Generating OpenTelemetry LogRecord")
                .setSeverity(Severity.ERROR)
                .setSeverityText("OMG guise this is so severe!")
                .setAttribute(AttributeKey.stringKey("foo"), "bar")
                .setObservedTimestamp(now)
                .setObservedTimestamp(now.toEpochMilli(), java.util.concurrent.TimeUnit.MILLISECONDS)
                .setTimestamp(now)
                .setTimestamp(now.toEpochMilli(), java.util.concurrent.TimeUnit.MILLISECONDS);

        if (span != null) {
            logRecordBuilder.setContext(Context.current().with(span));
        }

        try {
            throw new RuntimeException("This is a test exception for severity ERROR");
        } catch (RuntimeException e) {
            logRecordBuilder.setAttribute(AttributeKey.stringKey("exception.message"), e.getMessage());
            logRecordBuilder.setAttribute(AttributeKey.stringKey("exception.type"), e.getClass().getName());
            logRecordBuilder.setAttribute(AttributeKey.stringKey("exception.stacktrace"), Arrays.toString(e.getStackTrace()));
        }

        // emit the LogRecord
        logRecordBuilder.emit();
    }
}
