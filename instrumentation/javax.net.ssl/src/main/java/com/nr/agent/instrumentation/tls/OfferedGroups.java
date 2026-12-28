/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import javax.net.ssl.SSLParameters;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Attributes for the named groups a client offers, which show whether an application could negotiate hybrid
 * post-quantum key exchange. The negotiated group is not visible on TLS 1.3, so offered groups are all that is known.
 */
final class OfferedGroups {

    static final String GROUPS = "offeredGroups";
    static final String SOURCE = "offeredGroupsSource";
    static final String PQC_HYBRID_OFFERED = "pqcHybridOffered";

    static final String SOURCE_PARAMETERS = "parameters";
    static final String SOURCE_SYSTEM_PROPERTY = "system_property";
    static final String SOURCE_JDK_DEFAULT = "jdk_default";

    static final String NAMED_GROUPS_PROPERTY = "jdk.tls.namedGroups";

    private static final String JSSE_PACKAGE = "sun.security.ssl.";
    private static final String TLS_13 = "TLSv1.3";

    // SSLParameters#getNamedGroups is absent before JDK 20, and the agent compiles for Java 8.
    private static final Method GET_NAMED_GROUPS = findGetNamedGroups();
    private static final Map<String, String> IANA_NAMES = new HashMap<>();
    private static final Set<String> PQC_HYBRID_NAMES = new HashSet<>(
            Arrays.asList("X25519MLKEM768", "SecP256r1MLKEM768", "SecP384r1MLKEM1024"));

    static {
        // Keys are lowercase so that JDK spellings of the same group match.
        IANA_NAMES.put("x25519", "x25519");
        IANA_NAMES.put("x448", "x448");
        IANA_NAMES.put("secp256r1", "secp256r1");
        IANA_NAMES.put("prime256v1", "secp256r1");
        IANA_NAMES.put("secp384r1", "secp384r1");
        IANA_NAMES.put("secp521r1", "secp521r1");
        IANA_NAMES.put("x25519mlkem768", "X25519MLKEM768");
        IANA_NAMES.put("secp256r1mlkem768", "SecP256r1MLKEM768");
        IANA_NAMES.put("secp384r1mlkem1024", "SecP384r1MLKEM1024");
    }

    private OfferedGroups() {
    }

    /**
     * Adds the offered groups, their source and, when the groups are known, whether a hybrid group is among them.
     * {@code endpoint} is the socket or engine the parameters came from.
     */
    static void putAttributes(Map<String, Object> connection, SSLParameters parameters, Object endpoint) throws Exception {
        String[] names = parameters == null ? null : parametersGroups(parameters);
        String source = SOURCE_PARAMETERS;
        if (names == null && isJsse(endpoint)) {
            names = systemPropertyGroups();
            source = SOURCE_SYSTEM_PROPERTY;
        }
        if (names == null) {
            connection.put(SOURCE, SOURCE_JDK_DEFAULT);
            return;
        }

        List<String> ianaNames = new ArrayList<>(names.length);
        for (String name : names) {
            if (name != null) {
                ianaNames.add(ianaName(name));
            }
        }
        // A JDK without getNamedGroups has no hybrid group, so a hybrid in the property is a name it cannot use. JDK 17
        // sends only x25519 for X25519MLKEM768,x25519. JDK 20+ reports configured groups its protocols cannot use.
        if (source == SOURCE_SYSTEM_PROPERTY || (parameters != null && !offersTls13(parameters))) {
            removeTls13OnlyGroups(ianaNames);
        }
        CertificateAttributes.putIfPresent(connection, GROUPS, join(ianaNames));
        connection.put(SOURCE, source);
        connection.put(PQC_HYBRID_OFFERED, containsPqcHybrid(ianaNames));
    }

    static String ianaName(String jdkName) {
        String ianaName = IANA_NAMES.get(jdkName.toLowerCase(Locale.ROOT));
        return ianaName == null ? jdkName : ianaName;
    }

    // Hybrid groups exist only in TLS 1.3, and only on JDK 24 and newer.
    static void removeTls13OnlyGroups(List<String> ianaNames) {
        for (Iterator<String> it = ianaNames.iterator(); it.hasNext(); ) {
            String name = it.next();
            if (PQC_HYBRID_NAMES.contains(name) || name.toUpperCase(Locale.ROOT).contains("MLKEM")) {
                it.remove();
            }
        }
    }

    // Unset protocols mean the provider default, which includes TLS 1.3 where the JDK supports it.
    private static boolean offersTls13(SSLParameters parameters) {
        String[] protocols = parameters.getProtocols();
        return protocols == null || Arrays.asList(protocols).contains(TLS_13);
    }

    // Other providers, such as Netty OpenSSL or Conscrypt, do not read jdk.tls.namedGroups.
    private static boolean isJsse(Object endpoint) {
        return endpoint != null && endpoint.getClass().getName().startsWith(JSSE_PACKAGE);
    }

    static boolean containsPqcHybrid(List<String> ianaNames) {
        for (String name : ianaNames) {
            if (PQC_HYBRID_NAMES.contains(name)) {
                return true;
            }
        }
        return false;
    }

    static String join(List<String> names) {
        StringBuilder joined = new StringBuilder();
        for (String name : names) {
            if (joined.length() > 0) {
                joined.append(',');
            }
            joined.append(name);
        }
        return joined.toString();
    }

    // The JDK returns its default list for a client socket that never set groups, so on JDK 20+ this is the usual
    // source and the property is only consulted when the method is absent or returns null.
    private static String[] parametersGroups(SSLParameters parameters) throws Exception {
        if (GET_NAMED_GROUPS == null) {
            return null;
        }
        Object groups = GET_NAMED_GROUPS.invoke(parameters);
        return groups instanceof String[] ? (String[]) groups : null;
    }

    // The JDK reads this property once, when its SSL classes initialize. A value set later is reported here but was
    // not what the client offered.
    private static String[] systemPropertyGroups() {
        String value = System.getProperty(NAMED_GROUPS_PROPERTY);
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        List<String> names = new ArrayList<>();
        for (String entry : value.split(",")) {
            String trimmed = entry.trim();
            if (!trimmed.isEmpty()) {
                names.add(trimmed);
            }
        }
        return names.isEmpty() ? null : names.toArray(new String[0]);
    }

    private static Method findGetNamedGroups() {
        try {
            return SSLParameters.class.getMethod("getNamedGroups");
        } catch (NoSuchMethodException absentBeforeJdk20) {
            return null;
        }
    }
}
