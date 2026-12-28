/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import javax.security.auth.x500.X500Principal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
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
     * name. Any other attribute is written as its dotted OID and string value.
     */
    public static String name(X500Principal principal) {
        return decodeHexValues(principal.getName(X500Principal.RFC2253, ATTRIBUTE_NAMES));
    }

    // The JDK writes an attribute it has no name for as OID=#<hex of the DER value>. Values that are directory strings
    // are decoded and escaped as RFC 2253 string values; any other type keeps the hex form. A hex value is only ever
    // written by the JDK as #hex, since a string value containing # is escaped. The JDK also escapes = and #
    // wherever they appear, and so does escape().
    private static String decodeHexValues(String name) {
        if (name.indexOf("=#") < 0) {
            return name;
        }
        StringBuilder out = new StringBuilder(name.length());
        int i = 0;
        while (i < name.length()) {
            char c = name.charAt(i);
            if (c == '\\' && i + 1 < name.length()) {
                out.append(c).append(name.charAt(i + 1));
                i += 2;
            } else if (c == '=' && i + 1 < name.length() && name.charAt(i + 1) == '#') {
                int end = i + 2;
                while (end < name.length() && Character.digit(name.charAt(end), 16) >= 0) {
                    end++;
                }
                String hex = name.substring(i + 2, end);
                String decoded = decodeDirectoryString(hex);
                out.append('=').append(decoded == null ? "#" + hex : escape(decoded));
                i = end;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static String decodeDirectoryString(String hex) {
        try {
            if (hex.length() < 4 || hex.length() % 2 != 0) {
                return null;
            }
            byte[] der = new byte[hex.length() / 2];
            for (int i = 0; i < der.length; i++) {
                der[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
            }
            int lengthByte = der[1] & 0xff;
            int offset = 2;
            int length = lengthByte;
            if (lengthByte >= 0x80) {
                int lengthBytes = lengthByte & 0x7f;
                if (lengthBytes == 0 || lengthBytes > 3 || der.length < 2 + lengthBytes) {
                    return null;
                }
                length = 0;
                for (int i = 0; i < lengthBytes; i++) {
                    length = (length << 8) | (der[2 + i] & 0xff);
                }
                offset = 2 + lengthBytes;
            }
            if (der.length - offset != length) {
                return null;
            }
            Charset charset = charsetFor(der[0] & 0xff);
            return charset == null ? null : new String(der, offset, length, charset);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Charset charsetFor(int tag) {
        switch (tag) {
            case 0x0c: // UTF8String
                return StandardCharsets.UTF_8;
            case 0x13: // PrintableString
            case 0x16: // IA5String
                return StandardCharsets.US_ASCII;
            case 0x14: // TeletexString
                return StandardCharsets.ISO_8859_1;
            case 0x1e: // BMPString
                return StandardCharsets.UTF_16BE;
            case 0x1c: // UniversalString
                return Charset.forName("UTF-32BE");
            default:
                return null;
        }
    }

    private static String escape(String value) {
        StringBuilder escaped = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean special = ",+\"\\<>;=#".indexOf(c) >= 0
                    || (i == 0 && c == ' ')
                    || (i == value.length() - 1 && c == ' ');
            if (special) {
                escaped.append('\\');
            }
            escaped.append(c);
        }
        return escaped.toString();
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
