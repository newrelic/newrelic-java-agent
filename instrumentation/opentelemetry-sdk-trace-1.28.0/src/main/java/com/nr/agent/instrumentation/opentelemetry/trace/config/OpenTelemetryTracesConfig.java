/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.opentelemetry.trace.config;

import com.newrelic.api.agent.NewRelic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;

/**
 * Configuration for the OpenTelemetry traces signal of the hybrid agent.
 * <p>
 * The logs and metrics signals are configured in the opentelemetry-sdk-extension-autoconfigure modules. Both read the
 * same {@code opentelemetry.enabled} setting.
 */
public class OpenTelemetryTracesConfig {
    // We don't have any default excludes, but they should be added here if needed in the future
    public static final Set<String> DEFAULT_TRACER_EXCLUDES = new HashSet<>();

    public static final String COMMA_SEPARATOR = ",";

    public static final String OPENTELEMETRY_ENABLED = "opentelemetry.enabled";
    public static final Boolean OPENTELEMETRY_ENABLED_DEFAULT = false;
    public static final String OPENTELEMETRY_TRACES_ENABLED = "opentelemetry.traces.enabled";
    public static final Boolean OPENTELEMETRY_TRACES_ENABLED_DEFAULT = true;

    public static final String OPENTELEMETRY_TRACES_EXCLUDE = "opentelemetry.traces.exclude";
    public static final String OPENTELEMETRY_TRACES_INCLUDE = "opentelemetry.traces.include";

    /**
     * Get config for disabling all OpenTelemetry signals or to allow enablement of individual signals.
     *
     * @return boolean, false if all OTel signals are disabled, true if all OTel signals can be enabled.
     */
    public static boolean isOpenTelemetryEnabled() {
        return NewRelic.getAgent().getConfig().getValue(OPENTELEMETRY_ENABLED, OPENTELEMETRY_ENABLED_DEFAULT);
    }

    /**
     * Get config for enabling/disabling OpenTelemetry Trace signals.
     *
     * @return boolean, false if OTel Trace signals are disabled, true if they are enabled.
     */
    public static boolean isOpenTelemetryTracesEnabled() {
        return isOpenTelemetryEnabled() && NewRelic.getAgent().getConfig().getValue(OPENTELEMETRY_TRACES_ENABLED, OPENTELEMETRY_TRACES_ENABLED_DEFAULT);
    }

    /**
     * Creates a combined list of excludes based on the precedence of:
     * user excludes > user includes > default excludes
     *
     * @return a final combined list of excluded OpenTelemetry Tracers
     */
    public static List<String> getOpenTelemetryTracesExcludes() {
        NewRelic.getAgent().getLogger().log(Level.INFO, "Default excluded OpenTelemetry tracers: " + DEFAULT_TRACER_EXCLUDES);

        // User configured includes take precedence over default excludes, so we filter them out.
        getOpenTelemetryTracesIncludes().forEach(DEFAULT_TRACER_EXCLUDES::remove);

        // Combine the remaining default excludes with the user configured excludes for the final excludes list.
        List<String> excludedTracers = getUniqueStrings(OPENTELEMETRY_TRACES_EXCLUDE, COMMA_SEPARATOR);
        excludedTracers.addAll(DEFAULT_TRACER_EXCLUDES);
        return excludedTracers;
    }

    /**
     * Get a list of OpenTelemetry Traces includes.
     *
     * @return list of OpenTelemetry Traces includes
     */
    public static List<String> getOpenTelemetryTracesIncludes() {
        return getUniqueStrings(OPENTELEMETRY_TRACES_INCLUDE, COMMA_SEPARATOR);
    }

    /**
     * Checks if the provided instrumentationScopeName is in the list of excluded Tracers.
     *
     * @param instrumentationScopeName Name of the OpenTelemetry instrumentation
     * @return true if the Tracer is disabled, false if enabled
     */
    public static boolean isOpenTelemetryTracerDisabled(String instrumentationScopeName) {
        List<String> openTelemetryTracesExcludes = getOpenTelemetryTracesExcludes();
        return openTelemetryTracesExcludes.contains(instrumentationScopeName);
    }

    /**
     * Get a unique list of Strings from a config value that is either a list or a String that uses a separator character.
     */
    protected static List<String> getUniqueStrings(String key, String separator) {
        Object val = NewRelic.getAgent().getConfig().getValue(key);
        if (val instanceof String && !((String) val).isEmpty()) {
            return getUniqueStringsFromString((String) val, separator);
        }
        if (val instanceof Collection<?> && !((Collection<?>) val).isEmpty()) {
            return getUniqueStringsFromCollection((Collection<?>) val);
        }
        return Collections.emptyList();
    }

    private static List<String> getUniqueStringsFromCollection(Collection<?> values) {
        List<String> result = new ArrayList<>(values.size());
        for (Object value : values) {
            String val;
            if (value instanceof Integer) {
                val = String.valueOf(value);
            } else if (value instanceof Long) {
                val = String.valueOf(value);
            } else {
                val = (String) value;
            }
            val = val.trim();
            if (val.length() != 0 && !result.contains(val)) {
                result.add(val);
            }
        }
        return result;
    }

    private static List<String> getUniqueStringsFromString(String valuesString, String separator) {
        String[] valuesArray = valuesString.split(separator);
        List<String> result = new ArrayList<>(valuesArray.length);
        for (String value : valuesArray) {
            value = value.trim();
            if (!value.isEmpty() && !result.contains(value)) {
                result.add(value);
            }
        }
        return result;
    }
}
