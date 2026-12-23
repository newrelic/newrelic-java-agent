/*
 *
 *  * Copyright 2022 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.log4j1;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.logging.AppLoggingUtils;
import com.newrelic.agent.bridge.logging.LogAttributeKey;
import com.newrelic.api.agent.NewRelic;
import org.apache.log4j.spi.LoggingEvent;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.newrelic.agent.bridge.logging.AppLoggingUtils.*;

public class Log4j1Util {
    // Keep track of first time a log4j1 configuration is loaded and instrumented
    public static AtomicBoolean log4j1Instrumented = new AtomicBoolean(false);

    public static void setLog4j1Enabled() {
        if (!log4j1Instrumented.getAndSet(true)) {
            NewRelic.incrementCounter("Supportability/Logging/Java/Log4j1/enabled");
        }
    }

    public static String appendAgentMetadataIfLocalDecoratingEnabled(String formattedLogMessage) {
        if (formattedLogMessage != null && isApplicationLoggingLocalDecoratingEnabled()) {
            int breakLine = formattedLogMessage.lastIndexOf("\n");
            StringBuilder builder = new StringBuilder(formattedLogMessage);
            if (breakLine != -1) {
                builder.replace(breakLine, breakLine + 1, "");
            }
            return builder.append(getLinkingMetadataBlob()).append("\n").toString();
        }
        return formattedLogMessage;
    }

    public static void generateMetricsAndOrLogEventIfEnabled(LoggingEvent event) {
        if (isApplicationLoggingEnabled()) {
            if (isApplicationLoggingMetricsEnabled()) {
                generateLogMetrics(event);
            }
            if (isApplicationLoggingForwardingEnabled()) {
                recordNewRelicLogEvent(event);
            }
        }
    }

    private static void generateLogMetrics(LoggingEvent event) {
        NewRelic.incrementCounter("Logging/lines");
        NewRelic.incrementCounter("Logging/lines/" + event.getLevel().toString());
    }

    private static void recordNewRelicLogEvent(LoggingEvent event) {
        boolean isAppLoggingContextDataEnabled = AppLoggingUtils.isAppLoggingContextDataEnabled();
        if (shouldCreateNewRelicLogEventFor(event, isAppLoggingContextDataEnabled)) {
            Map<LogAttributeKey, Object> logEventMap = LoggingEventMap.from(event, isAppLoggingContextDataEnabled);
            AgentBridge.getAgent().getLogSender().recordLogEvent(logEventMap);
            reportErrorIfEnabled(event);
        }
    }

    private static void reportErrorIfEnabled(LoggingEvent event) {
        if (event.getLevel() != null) {
            Throwable throwable = hasThrowable(event) ? event.getThrowableInformation().getThrowable() : null;
            Object message = event.getMessage();
            reportLoggedErrorIfEnabled(event.getLevel().toString(), message != null ? message.toString() : null, throwable);
        }
    }

    private static boolean shouldCreateNewRelicLogEventFor(LoggingEvent event, boolean isAppLoggingContextDataEnabled) {
        if (event == null) return false;
        return (event.getMessage() != null && !"".equals(event.getMessage().toString().trim())) ||
                    hasThrowable(event) ||
                    wouldLogContextData(event, isAppLoggingContextDataEnabled);
    }

    private static boolean wouldLogContextData(LoggingEvent event, boolean isAppLoggingContextDataEnabled) {
        Map<?, ?> mdc = event.getProperties();
        return isAppLoggingContextDataEnabled &&
                (AppLoggingUtils.isReportEmptyLogMessages() && mdc != null && !mdc.isEmpty());
    }

    private static boolean hasThrowable(LoggingEvent event) {
        return event.getThrowableInformation() != null &&
                event.getThrowableInformation().getThrowable() != null;
    }
}
