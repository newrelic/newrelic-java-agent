/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class OfferedGroupsTest {

    private String previousProperty;

    @Before
    public void saveProperty() throws Exception {
        // The JDK reads jdk.tls.namedGroups once, so initialize it before any test sets the property.
        jsseEngine();
        previousProperty = System.getProperty(OfferedGroups.NAMED_GROUPS_PROPERTY);
    }

    @After
    public void restoreProperty() {
        if (previousProperty == null) {
            System.clearProperty(OfferedGroups.NAMED_GROUPS_PROPERTY);
        } else {
            System.setProperty(OfferedGroups.NAMED_GROUPS_PROPERTY, previousProperty);
        }
    }

    private static SSLEngine jsseEngine() throws Exception {
        return TlsTestSupport.engine("localhost", 443);
    }

    @Test
    public void jdkNamesMapToIanaNames() {
        assertEquals("x25519", OfferedGroups.ianaName("X25519"));
        assertEquals("x448", OfferedGroups.ianaName("X448"));
        assertEquals("secp256r1", OfferedGroups.ianaName("prime256v1"));
        assertEquals("secp256r1", OfferedGroups.ianaName("secp256r1"));
        assertEquals("secp384r1", OfferedGroups.ianaName("secp384r1"));
        assertEquals("secp521r1", OfferedGroups.ianaName("secp521r1"));
        assertEquals("X25519MLKEM768", OfferedGroups.ianaName("x25519mlkem768"));
        assertEquals("SecP256r1MLKEM768", OfferedGroups.ianaName("SecP256r1MLKEM768"));
        assertEquals("SecP384r1MLKEM1024", OfferedGroups.ianaName("secp384r1mlkem1024"));
    }

    @Test
    public void otherNamesPassThroughUnchanged() {
        assertEquals("ffdhe2048", OfferedGroups.ianaName("ffdhe2048"));
        assertEquals("Custom-Group", OfferedGroups.ianaName("Custom-Group"));
    }

    @Test
    public void hybridDetectionMatchesOnlyTheThreeHybridGroups() {
        assertTrue(OfferedGroups.containsPqcHybrid(Arrays.asList("x25519", "X25519MLKEM768")));
        assertTrue(OfferedGroups.containsPqcHybrid(Collections.singletonList("SecP256r1MLKEM768")));
        assertTrue(OfferedGroups.containsPqcHybrid(Collections.singletonList("SecP384r1MLKEM1024")));
        assertFalse(OfferedGroups.containsPqcHybrid(Arrays.asList("x25519", "secp384r1", "ffdhe2048")));
        assertFalse(OfferedGroups.containsPqcHybrid(Collections.<String>emptyList()));
    }

    @Test
    public void propertyGroupsAreMappedInOfferedOrder() throws Exception {
        System.setProperty(OfferedGroups.NAMED_GROUPS_PROPERTY, " secp384r1 , X25519 ,,prime256v1");

        Map<String, Object> connection = new HashMap<>();
        OfferedGroups.putAttributes(connection, null, jsseEngine());

        assertEquals("secp384r1,x25519,secp256r1", connection.get("offeredGroups"));
        assertEquals("system_property", connection.get("offeredGroupsSource"));
        assertEquals(false, connection.get("pqcHybridOffered"));
    }

    @Test
    public void hybridGroupInPropertyIsNotReported() throws Exception {
        // No JDK without SSLParameters#getNamedGroups supports ML-KEM. JDK 17 sends only x25519 for this value.
        System.setProperty(OfferedGroups.NAMED_GROUPS_PROPERTY, "X25519MLKEM768,x25519,SecP256r1MLKEM768,secp256r1");

        Map<String, Object> connection = new HashMap<>();
        OfferedGroups.putAttributes(connection, null, jsseEngine());

        assertEquals("x25519,secp256r1", connection.get("offeredGroups"));
        assertEquals("system_property", connection.get("offeredGroupsSource"));
        assertEquals(false, connection.get("pqcHybridOffered"));
    }

    @Test
    public void unsetOrBlankPropertyReportsJdkDefaultWithoutGroups() throws Exception {
        for (String value : new String[] { null, "", "   ", " , , " }) {
            if (value == null) {
                System.clearProperty(OfferedGroups.NAMED_GROUPS_PROPERTY);
            } else {
                System.setProperty(OfferedGroups.NAMED_GROUPS_PROPERTY, value);
            }
            Map<String, Object> connection = new HashMap<>();
            OfferedGroups.putAttributes(connection, null, jsseEngine());

            assertEquals("jdk_default", connection.get("offeredGroupsSource"));
            assertNull(connection.get("offeredGroups"));
            assertFalse(connection.containsKey("pqcHybridOffered"));
        }
    }

    @Test
    public void propertyIsIgnoredForNonJsseEndpoints() throws Exception {
        System.setProperty(OfferedGroups.NAMED_GROUPS_PROPERTY, "x25519,X25519MLKEM768");

        Map<String, Object> connection = new HashMap<>();
        OfferedGroups.putAttributes(connection, null, new Object());

        assertEquals("jdk_default", connection.get("offeredGroupsSource"));
        assertNull(connection.get("offeredGroups"));
        assertFalse(connection.containsKey("pqcHybridOffered"));
    }

    @Test
    public void tls13OnlyGroupsAreDroppedWhenTls13IsNotEnabled() {
        List<String> names = new ArrayList<>(Arrays.asList("X25519MLKEM768", "x25519", "SecP256r1MLKEM768", "FutureMLKEM1024", "secp384r1"));
        OfferedGroups.removeTls13OnlyGroups(names);

        assertEquals(Arrays.asList("x25519", "secp384r1"), names);
    }

    @Test
    public void propertyHybridsAreDroppedForTls12OnlyParameters() throws Exception {
        Assume.assumeFalse(TlsTestSupport.hasMethod("getNamedGroups"));
        System.setProperty(OfferedGroups.NAMED_GROUPS_PROPERTY, "X25519MLKEM768,x25519");
        SSLParameters parameters = new SSLParameters();
        parameters.setProtocols(new String[] { "TLSv1.2" });

        Map<String, Object> connection = new HashMap<>();
        OfferedGroups.putAttributes(connection, parameters, jsseEngine());

        assertEquals("x25519", connection.get("offeredGroups"));
        assertEquals(false, connection.get("pqcHybridOffered"));
    }

    @Test
    public void offeredGroupsAreCapped() throws Exception {
        StringBuilder names = new StringBuilder("secp384r1");
        for (int i = 0; i < 1000; i++) {
            names.append(",x25519");
        }
        System.setProperty(OfferedGroups.NAMED_GROUPS_PROPERTY, names.toString());

        Map<String, Object> connection = new HashMap<>();
        OfferedGroups.putAttributes(connection, null, jsseEngine());

        assertEquals(CertificateAttributes.MAX_STRING_LENGTH, ((String) connection.get("offeredGroups")).length());
        assertEquals(false, connection.get("pqcHybridOffered"));
    }

    @Test
    public void hybridDetectionUsesEveryGroupPastTheCap() throws Exception {
        Assume.assumeTrue(TlsTestSupport.hasMethod("setNamedGroups", String[].class));
        String[] names = new String[1001];
        for (int i = 0; i < 1000; i++) {
            names[i] = "group" + i; // setNamedGroups rejects duplicates
        }
        names[1000] = "X25519MLKEM768";
        SSLParameters parameters = new SSLParameters();
        SSLParameters.class.getMethod("setNamedGroups", String[].class).invoke(parameters, new Object[] { names });

        Map<String, Object> connection = new HashMap<>();
        OfferedGroups.putAttributes(connection, parameters, jsseEngine());

        assertEquals("parameters", connection.get("offeredGroupsSource"));
        assertEquals(CertificateAttributes.MAX_STRING_LENGTH, ((String) connection.get("offeredGroups")).length());
        assertTrue("a hybrid group past the cap still counts", (Boolean) connection.get("pqcHybridOffered"));
    }
}
