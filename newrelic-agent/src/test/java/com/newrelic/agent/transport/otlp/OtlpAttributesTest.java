/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.transport.otlp;

import io.opentelemetry.proto.common.v1.AnyValue;
import io.opentelemetry.proto.common.v1.KeyValue;
import io.opentelemetry.proto.resource.v1.Resource;
import org.junit.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class OtlpAttributesTest {

    @Test
    public void hexToBytesDecodesFullLengthIds() {
        assertArrayEquals(new byte[] { 0x01, 0x23, 0x45, 0x67, (byte) 0x89, (byte) 0xab, (byte) 0xcd, (byte) 0xef },
                OtlpAttributes.hexToBytes("0123456789abcdef", 8));
    }

    @Test
    public void hexToBytesIsCaseInsensitive() {
        assertArrayEquals(OtlpAttributes.hexToBytes("0123456789abcdef", 8), OtlpAttributes.hexToBytes("0123456789ABCDEF", 8));
    }

    @Test
    public void hexToBytesLeftPadsShortIds() {
        assertArrayEquals(new byte[] { 0, 0, 0, 0, 0, 0, 0x0a, (byte) 0xbc }, OtlpAttributes.hexToBytes("abc", 8));
    }

    @Test
    public void hexToBytesRejectsInvalidIds() {
        assertNull(OtlpAttributes.hexToBytes(null, 8));
        assertNull(OtlpAttributes.hexToBytes("", 8));
        assertNull(OtlpAttributes.hexToBytes("0123456789abcdef0", 8));
        assertNull(OtlpAttributes.hexToBytes("0123456789abcdeg", 8));
        assertNull(OtlpAttributes.hexToBytes("0000000000000000", 8));
    }

    @Test
    public void buildAnyValueMapsIntegersWithinInt64ToIntValue() {
        assertEquals(AnyValue.ValueCase.INT_VALUE, OtlpAttributes.buildAnyValue(3).getValueCase());
        assertEquals(AnyValue.ValueCase.INT_VALUE, OtlpAttributes.buildAnyValue(new AtomicInteger(3)).getValueCase());
        assertEquals(7L, OtlpAttributes.buildAnyValue(new AtomicLong(7L)).getIntValue());
        assertEquals(Long.MAX_VALUE, OtlpAttributes.buildAnyValue(BigInteger.valueOf(Long.MAX_VALUE)).getIntValue());
        assertEquals(Long.MIN_VALUE, OtlpAttributes.buildAnyValue(BigInteger.valueOf(Long.MIN_VALUE)).getIntValue());
    }

    @Test
    public void buildAnyValueMapsIntegersOutsideInt64ToStringValue() {
        BigInteger tooBig = BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE);
        BigInteger tooSmall = BigInteger.valueOf(Long.MIN_VALUE).subtract(BigInteger.ONE);
        assertEquals(tooBig.toString(), OtlpAttributes.buildAnyValue(tooBig).getStringValue());
        assertEquals(tooSmall.toString(), OtlpAttributes.buildAnyValue(tooSmall).getStringValue());
    }

    @Test
    public void buildAnyValueMapsFloatingPointToDoubleValue() {
        assertEquals(AnyValue.ValueCase.DOUBLE_VALUE, OtlpAttributes.buildAnyValue(1.5f).getValueCase());
        assertEquals(AnyValue.ValueCase.DOUBLE_VALUE, OtlpAttributes.buildAnyValue(2.5d).getValueCase());
        assertEquals(12.34d, OtlpAttributes.buildAnyValue(new BigDecimal("12.34")).getDoubleValue(), 0d);
    }

    @Test
    public void nonFiniteNumbersAreOmitted() {
        assertNull(OtlpAttributes.buildAnyValue(Double.NaN));
        assertNull(OtlpAttributes.buildAnyValue(Double.POSITIVE_INFINITY));
        assertNull(OtlpAttributes.buildAnyValue(Float.NEGATIVE_INFINITY));
        assertNull(OtlpAttributes.buildAttribute("key", Double.NaN));
        assertNull(OtlpAttributes.buildAttribute("key", Double.POSITIVE_INFINITY));
        assertEquals(1, OtlpAttributes.buildAttributes(java.util.Collections.<String, Object>singletonMap("key", 1.5d),
                java.util.Collections.<String>emptySet()).size());
        assertEquals(0, OtlpAttributes.buildAttributes(java.util.Collections.<String, Object>singletonMap("key", Double.NaN),
                java.util.Collections.<String>emptySet()).size());
    }

    private static String repeat(String unit, int count) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < count; i++) {
            builder.append(unit);
        }
        return builder.toString();
    }

    @Test
    public void truncateKeepsAtMost4094CharactersAndLeavesShorterValuesAlone() {
        assertEquals(repeat("a", 4094), OtlpAttributes.truncate(repeat("a", 4094)));
        assertEquals(repeat("a", 4094), OtlpAttributes.truncate(repeat("a", 5000)));
        assertEquals("short", OtlpAttributes.truncate("short"));
    }

    @Test
    public void truncateDoesNotSplitASurrogatePair() {
        String emoji = new String(Character.toChars(0x1F600));
        // 4093 characters followed by a pair: the pair would straddle the limit, so it is removed whole
        String value = repeat("a", 4093) + emoji + "tail";
        assertEquals(repeat("a", 4093), OtlpAttributes.truncate(value));
        // Pairs that end exactly at the limit are kept
        assertEquals(repeat(emoji, 2047), OtlpAttributes.truncate(repeat(emoji, 3000)));
    }

    @Test
    public void buildAnyValueTruncatesStringValues() {
        assertEquals(4094, OtlpAttributes.buildAnyValue(repeat("a", 10000)).getStringValue().length());
        assertEquals(4094, OtlpAttributes.buildAnyValue(new StringBuilder(repeat("b", 10000))).getStringValue().length());
    }

    @Test
    public void buildAttributeDropsKeysOver255Characters() {
        assertEquals(255, OtlpAttributes.buildAttribute(repeat("k", 255), "v").getKey().length());
        assertNull(OtlpAttributes.buildAttribute(repeat("k", 256), "v"));
    }

    @Test
    public void limitKeepsEverythingWhenWithinTheMaximum() {
        List<KeyValue> attributes = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            attributes.add(OtlpAttributes.buildAttribute("key" + i, "v"));
        }
        assertEquals(attributes, OtlpAttributes.limit(attributes, 3, key -> 0));
    }

    @Test
    public void limitDropsTheHighestTierFirstInAStableOrder() {
        List<KeyValue> attributes = new ArrayList<>();
        for (String key : new String[] { "c2", "a1", "b2", "a2", "c1", "b1" }) {
            attributes.add(OtlpAttributes.buildAttribute(key, "v"));
        }
        // Keys that end in 1 are tier 1 and kept first. Of the tier 2 keys, the last in key order is dropped first.
        List<KeyValue> kept = OtlpAttributes.limit(attributes, 4, key -> key.endsWith("1") ? 1 : 2);
        List<String> keys = new ArrayList<>();
        for (KeyValue keyValue : kept) {
            keys.add(keyValue.getKey());
        }
        assertEquals(java.util.Arrays.asList("a1", "b1", "c1", "a2"), keys);
    }

    @Test
    public void buildResourceKeepsRequiredAttributesAndDropsDisplayHostThenTagsWhenOver64() {
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("service.name", "My App");
        attributes.put("instrumentation.provider", "apm");
        attributes.put("entity.guid", "guid");
        attributes.put("entity.name", "My App");
        attributes.put("hostname", "host-1");
        attributes.put("host.displayName", "display");
        for (int i = 0; i < 70; i++) {
            attributes.put(String.format("tags.label%02d", i), "v");
        }

        Resource resource = OtlpAttributes.buildResource(attributes);

        Map<String, Object> result = OtlpTestUtil.toMap(resource.getAttributesList());
        assertEquals(64, result.size());
        for (String required : new String[] { "service.name", "instrumentation.provider", "entity.guid", "entity.name", "hostname" }) {
            assertTrue(required, result.containsKey(required));
        }
        assertFalse(result.containsKey("host.displayName"));
        assertTrue(result.containsKey("tags.label00"));
        assertFalse(result.containsKey("tags.label69"));
    }

    @Test
    public void sanitizeReplacesEachUnpairedSurrogateWithTheReplacementCharacter() {
        assertEquals("a\uFFFDb", OtlpAttributes.sanitize("a\uD800b"));
        assertEquals("a\uFFFDb", OtlpAttributes.sanitize("a\uDC00b"));
        assertEquals("tail\uFFFD", OtlpAttributes.sanitize("tail\uD800"));
        assertEquals("\uFFFD\uFFFD", OtlpAttributes.sanitize("\uDC00\uD800"));
        // A low surrogate followed by a high one is two unpaired characters, not a pair
        assertEquals("\uFFFDx\uFFFD", OtlpAttributes.sanitize("\uDC00x\uD800"));
    }

    @Test
    public void sanitizeKeepsValidPairsAndStringsWithoutSurrogates() {
        String emoji = new String(Character.toChars(0x1F600));
        assertEquals("ok" + emoji + "ok", OtlpAttributes.sanitize("ok" + emoji + "ok"));
        assertEquals("a\uFFFD" + emoji + "b", OtlpAttributes.sanitize("a\uD800" + emoji + "b"));
        String plain = "plain text";
        assertSame(plain, OtlpAttributes.sanitize(plain));
    }

    @Test
    public void unpairedSurrogatesAreEncodedAsTheReplacementCharacterNotAQuestionMark() {
        byte[] bytes = OtlpAttributes.buildAttribute("k\uD800", "a\uDC00b").toByteArray();

        String decoded = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(decoded.contains("k\uFFFD"));
        assertTrue(decoded.contains("a\uFFFDb"));
        assertFalse(decoded.contains("?"));
    }

    @Test
    public void floatsAreSentAsTheirShortestDecimalValue() {
        assertEquals(1.1, OtlpAttributes.buildAnyValue(1.1f).getDoubleValue(), 0.0);
        assertEquals(AnyValue.ValueCase.DOUBLE_VALUE, OtlpAttributes.buildAnyValue(0.1f).getValueCase());
        assertEquals(0.1, OtlpAttributes.buildAnyValue(0.1f).getDoubleValue(), 0.0);
        assertEquals(3.4028235E38, OtlpAttributes.buildAnyValue(Float.MAX_VALUE).getDoubleValue(), 0.0);
    }

    @Test
    public void nonFiniteFloatsAreOmitted() {
        assertNull(OtlpAttributes.buildAnyValue(Float.NaN));
        assertNull(OtlpAttributes.buildAnyValue(Float.POSITIVE_INFINITY));
        assertNull(OtlpAttributes.buildAnyValue(Float.NEGATIVE_INFINITY));
    }
}
