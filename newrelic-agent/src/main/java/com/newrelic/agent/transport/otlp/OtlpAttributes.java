/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.transport.otlp;

import com.newrelic.agent.Agent;
import io.opentelemetry.proto.common.v1.AnyValue;
import io.opentelemetry.proto.common.v1.InstrumentationScope;
import io.opentelemetry.proto.common.v1.KeyValue;
import io.opentelemetry.proto.resource.v1.Resource;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.ToIntFunction;
import java.util.logging.Level;

/**
 * Builds OTLP messages shared by every signal: {@code KeyValue}, {@code AnyValue}, {@code Resource} and
 * {@code InstrumentationScope} (see opentelemetry/proto/common/v1/common.proto and resource/v1/resource.proto).
 */
final class OtlpAttributes {

    static final int TRACE_ID_BYTES = 16;
    static final int SPAN_ID_BYTES = 8;

    static final String SCOPE_NAME = "newrelic-java-agent";
    static final String SERVICE_NAME = "service.name";
    static final String OTEL_SCOPE_NAME = "otel.scope.name";
    static final String OTEL_SCOPE_VERSION = "otel.scope.version";
    // Deprecated aliases of otel.scope.*; the OTel bridge records both
    static final String OTEL_LIBRARY_NAME = "otel.library.name";
    static final String OTEL_LIBRARY_VERSION = "otel.library.version";

    // New Relic's OTLP ingest keeps at most 4094 characters of a string value (its documentation says 4095), and at most 255 characters of a key.
    // It also prunes records with more than 128 attributes and Resources with more than 64, so the limits are applied here to make the result predictable.
    static final int MAX_VALUE_LENGTH = 4094;
    static final int MAX_KEY_LENGTH = 255;
    static final int MAX_LOG_RECORD_ATTRIBUTES = 128;
    static final int MAX_RESOURCE_ATTRIBUTES = 64;

    // Resource attributes that are never dropped before the others
    private static final Set<String> REQUIRED_RESOURCE_ATTRIBUTES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "entity.guid", "entity.name", "hostname", SERVICE_NAME, "instrumentation.provider")));
    private static final String DISPLAY_HOST = "host.displayName";

    private OtlpAttributes() {
    }

    /**
     * Replaces each unpaired surrogate, which can't be encoded as UTF-8, with U+FFFD. protobuf-java would otherwise write a
     * '?', and some runtimes also log a warning with a stack trace for every such string.
     *
     * @return the same string if it has no unpaired surrogates
     */
    static String sanitize(String value) {
        StringBuilder sanitized = null;
        int length = value.length();
        for (int i = 0; i < length; i++) {
            char c = value.charAt(i);
            boolean unpaired;
            if (Character.isHighSurrogate(c) && i + 1 < length && Character.isLowSurrogate(value.charAt(i + 1))) {
                // A valid pair: keep both characters
                if (sanitized != null) {
                    sanitized.append(c).append(value.charAt(i + 1));
                }
                i++;
                continue;
            }
            unpaired = Character.isSurrogate(c);
            if (unpaired && sanitized == null) {
                sanitized = new StringBuilder(length).append(value, 0, i);
            }
            if (sanitized != null) {
                sanitized.append(unpaired ? '\uFFFD' : c);
            }
        }
        return sanitized == null ? value : sanitized.toString();
    }

    /**
     * Truncates a string to {@link #MAX_VALUE_LENGTH} UTF-16 code units, without splitting a surrogate pair.
     */
    static String truncate(String value) {
        if (value.length() <= MAX_VALUE_LENGTH) {
            return value;
        }
        int end = MAX_VALUE_LENGTH;
        if (Character.isHighSurrogate(value.charAt(end - 1))) {
            end--;
        }
        Agent.LOG.log(Level.FINEST, "Truncating an OTLP string value of {0} characters to {1}", value.length(), end);
        return value.substring(0, end);
    }

    /**
     * Keeps at most {@code max} attributes. When there are more, attributes are dropped from the highest tier first, and
     * in reverse key order within a tier, so that the same attributes are always dropped.
     *
     * @param tier the drop priority of a key: attributes with a lower tier are kept in preference to those with a higher one
     */
    static List<KeyValue> limit(List<KeyValue> attributes, int max, ToIntFunction<String> tier) {
        if (attributes.size() <= max) {
            return attributes;
        }
        List<KeyValue> sorted = new ArrayList<>(attributes);
        sorted.sort(Comparator.<KeyValue>comparingInt(attribute -> tier.applyAsInt(attribute.getKey())).thenComparing(KeyValue::getKey));
        Agent.LOG.log(Level.FINE, "Dropping {0} OTLP attribute(s) over the limit of {1}", sorted.size() - max, max);
        return new ArrayList<>(sorted.subList(0, max));
    }

    // Required attributes first, then tags.* labels and anything else, with host.displayName dropped first
    private static int resourceTier(String key) {
        if (REQUIRED_RESOURCE_ATTRIBUTES.contains(key)) {
            return 0;
        }
        return DISPLAY_HOST.equals(key) ? 2 : 1;
    }

    /**
     * Builds a {@code KeyValue} for every entry of the map, skipping null maps, null keys, null values and excluded keys.
     */
    static List<KeyValue> buildAttributes(Map<String, ?> attributes, Set<String> excludedKeys) {
        if (attributes == null) {
            return Collections.emptyList();
        }
        List<KeyValue> result = new ArrayList<>(attributes.size());
        for (Map.Entry<String, ?> entry : attributes.entrySet()) {
            if (!excludedKeys.contains(entry.getKey())) {
                KeyValue attribute = buildAttribute(entry.getKey(), entry.getValue());
                if (attribute != null) {
                    result.add(attribute);
                }
            }
        }
        return result;
    }

    static KeyValue buildAttribute(String key, Object value) {
        if (key == null || value == null) {
            return null;
        }
        key = sanitize(key);
        if (key.length() > MAX_KEY_LENGTH) {
            Agent.LOG.log(Level.FINEST, "Dropping an OTLP attribute because its key is longer than {0} characters: {1}...", MAX_KEY_LENGTH,
                    key.substring(0, 50));
            return null;
        }
        AnyValue anyValue = buildAnyValue(value);
        return anyValue == null ? null : KeyValue.newBuilder().setKey(key).setValue(anyValue).build();
    }

    /**
     * Builds the fields of an {@code AnyValue}. Integers outside the signed 64-bit range, and values that aren't strings, booleans or numbers, are written as strings,
     * which matches how they are serialized to JSON for the collector.
     *
     * @return the value, or null for NaN and infinite numbers, which are omitted
     */
    static AnyValue buildAnyValue(Object value) {
        if (value instanceof String) {
            return AnyValue.newBuilder().setStringValue(truncate(sanitize((String) value))).build();
        } else if (value instanceof Boolean) {
            return AnyValue.newBuilder().setBoolValue((Boolean) value).build();
        } else if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte
                || value instanceof AtomicInteger || value instanceof AtomicLong) {
            return AnyValue.newBuilder().setIntValue(((Number) value).longValue()).build();
        } else if (value instanceof BigInteger) {
            // int_value is a signed 64-bit integer, so larger values are sent as strings to avoid overflow or loss of precision
            BigInteger bigInteger = (BigInteger) value;
            return bigInteger.bitLength() < Long.SIZE
                    ? AnyValue.newBuilder().setIntValue(bigInteger.longValue()).build()
                    : AnyValue.newBuilder().setStringValue(truncate(sanitize(bigInteger.toString()))).build();
        } else if (value instanceof Number) {
            // A float is converted through its shortest decimal form, as it is when serialized to JSON for the collector.
            // Widening it directly would send 1.1f as 1.100000023841858.
            double doubleValue = value instanceof Float ? Double.parseDouble(value.toString()) : ((Number) value).doubleValue();
            // NaN and infinities carry no useful meaning, so they are omitted
            if (Double.isNaN(doubleValue) || Double.isInfinite(doubleValue)) {
                return null;
            }
            return AnyValue.newBuilder().setDoubleValue(doubleValue).build();
        } else {
            return AnyValue.newBuilder().setStringValue(truncate(sanitize(String.valueOf(value)))).build();
        }
    }

    static Resource buildResource(Map<String, ?> resourceAttributes) {
        return Resource.newBuilder()
                .addAllAttributes(limit(buildAttributes(resourceAttributes, Collections.<String>emptySet()), MAX_RESOURCE_ATTRIBUTES,
                        OtlpAttributes::resourceTier))
                .build();
    }

    /**
     * Builds the scope for the given instrumentation library. The agent's own name and version are only used when the
     * library name is missing, so that a library name is never paired with the agent's version.
     */
    static InstrumentationScope buildScope(String libraryName, String libraryVersion) {
        boolean hasLibraryName = libraryName != null && !libraryName.isEmpty();
        InstrumentationScope.Builder builder = InstrumentationScope.newBuilder().setName(hasLibraryName ? sanitize(libraryName) : SCOPE_NAME);
        String version = hasLibraryName ? libraryVersion : Agent.getVersion();
        if (version != null) {
            builder.setVersion(sanitize(version));
        }
        return builder.build();
    }

    /**
     * Converts a hex id (e.g. a trace id or span guid) to the fixed size byte array OTLP requires. Shorter ids are left
     * padded with zeros, which matches how W3C trace context handles them.
     *
     * @return the id bytes, or null if the id is missing, too long, not hex, or all zeros (which OTLP treats as invalid)
     */
    static byte[] hexToBytes(String hex, int byteLength) {
        if (hex == null || hex.isEmpty() || hex.length() > byteLength * 2) {
            return null;
        }
        int padding = byteLength * 2 - hex.length();
        byte[] result = new byte[byteLength];
        boolean allZeros = true;
        for (int i = 0; i < byteLength; i++) {
            int high = hexDigit(hex, 2 * i - padding);
            int low = hexDigit(hex, 2 * i + 1 - padding);
            if (high < 0 || low < 0) {
                return null;
            }
            result[i] = (byte) ((high << 4) | low);
            allZeros &= result[i] == 0;
        }
        return allZeros ? null : result;
    }

    // Positions before the start of the string are padding and read as zero
    private static int hexDigit(String hex, int index) {
        return index < 0 ? 0 : Character.digit(hex.charAt(index), 16);
    }
}
