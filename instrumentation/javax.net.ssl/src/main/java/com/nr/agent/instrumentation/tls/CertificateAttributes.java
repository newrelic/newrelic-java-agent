/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import javax.security.auth.x500.X500Principal;
import java.security.PublicKey;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECKey;
import java.security.interfaces.RSAKey;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Attribute values for {@code SSLPeerCertificate} events, named to match the Python, Node and Ruby agents.
 */
public final class CertificateAttributes {

    static final int MAX_STRING_LENGTH = 4096;

    private static final Map<String, String> SIGNATURE_ALGORITHMS = new HashMap<>();

    static {
        SIGNATURE_ALGORITHMS.put("1.2.840.113549.1.1.5", "sha1WithRSAEncryption");
        SIGNATURE_ALGORITHMS.put("1.2.840.113549.1.1.10", "rsassaPss");
        SIGNATURE_ALGORITHMS.put("1.2.840.113549.1.1.11", "sha256WithRSAEncryption");
        SIGNATURE_ALGORITHMS.put("1.2.840.113549.1.1.12", "sha384WithRSAEncryption");
        SIGNATURE_ALGORITHMS.put("1.2.840.113549.1.1.13", "sha512WithRSAEncryption");
        SIGNATURE_ALGORITHMS.put("1.2.840.10045.4.3.2", "ecdsa-with-SHA256");
        SIGNATURE_ALGORITHMS.put("1.2.840.10045.4.3.3", "ecdsa-with-SHA384");
        SIGNATURE_ALGORITHMS.put("1.2.840.10045.4.3.4", "ecdsa-with-SHA512");
        SIGNATURE_ALGORITHMS.put("1.3.101.112", "ED25519");
        SIGNATURE_ALGORITHMS.put("1.3.101.113", "ED448");
    }

    private static final Map<String, String> ATTRIBUTE_NAMES;

    static {
        Map<String, String> names = new HashMap<>();
        names.put("1.2.840.113549.1.9.1", "emailAddress");
        names.put("2.5.4.5", "serialNumber");
        names.put("1.3.6.1.4.1.311.60.2.1.3", "jurisdictionC");
        names.put("1.3.6.1.4.1.311.60.2.1.2", "jurisdictionST");
        names.put("1.3.6.1.4.1.311.60.2.1.1", "jurisdictionL");
        names.put("2.5.4.15", "businessCategory");
        names.put("2.5.4.17", "postalCode");
        ATTRIBUTE_NAMES = Collections.unmodifiableMap(names);
    }

    private CertificateAttributes() {
    }

    /**
     * RFC 2253 name, with short names for the attributes common in server certificates that RFC 2253 itself does not
     * name.
     */
    public static String name(X500Principal principal) {
        return principal.getName(X500Principal.RFC2253, ATTRIBUTE_NAMES);
    }

    public static String signatureAlgorithm(X509Certificate certificate) {
        String oid = certificate.getSigAlgOID();
        String name = SIGNATURE_ALGORITHMS.get(oid);
        return name == null ? oid : name;
    }

    public static String keyAlgorithm(PublicKey key) {
        // JDK 15+ reports both Edwards curves as "EdDSA" and JDK 11 reports an OID, so read the curve OID
        // (1.3.101.112 or 1.3.101.113) from the encoded SubjectPublicKeyInfo instead.
        byte[] spki = key.getEncoded();
        if (spki != null && spki.length > 8 && spki[4] == 0x06 && spki[5] == 0x03 && spki[6] == 0x2b && spki[7] == 0x65) {
            if (spki[8] == 0x70) {
                return "Ed25519";
            }
            if (spki[8] == 0x71) {
                return "Ed448";
            }
        }
        return key.getAlgorithm();
    }

    public static Integer keySize(PublicKey key) {
        if (key instanceof RSAKey) {
            return ((RSAKey) key).getModulus().bitLength();
        }
        if (key instanceof ECKey) {
            return ((ECKey) key).getParams().getCurve().getField().getFieldSize();
        }
        return null;
    }

    public static String serialNumber(X509Certificate certificate) {
        return certificate.getSerialNumber().toString(16);
    }

    static void putIfPresent(Map<String, Object> event, String name, Object value) {
        if (value instanceof String && ((String) value).length() > MAX_STRING_LENGTH) {
            event.put(name, ((String) value).substring(0, MAX_STRING_LENGTH));
        } else if (value != null) {
            event.put(name, value);
        }
    }
}
