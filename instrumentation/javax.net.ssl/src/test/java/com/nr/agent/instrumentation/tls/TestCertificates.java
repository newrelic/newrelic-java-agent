/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/**
 * Builds X.509 v3 certificates in DER at test time, so tests control the key, subject and serial number without a
 * certificate library.
 */
final class TestCertificates {

    static final String RSA_ROOT_SUBJECT = "CN=Test RSA Root+UID=root-01,OU=Plateforme Z\u00fcrich,O=Example Corp,L=Portland,ST=Oregon,C=US";
    static final String RSA_LEAF_SUBJECT = "CN=localhost,O=Example Corp";
    static final String ORGANIZATION_IDENTIFIER_SUBJECT = "CN=localhost,2.5.4.97=VATDE-1,O=Example Corp";
    static final String EC_SUBJECT = "CN=localhost,OU=EC,O=Example Corp";
    static final BigInteger ROOT_SERIAL = BigInteger.valueOf(0x0abc);
    static final long NOT_AFTER_MILLIS = System.currentTimeMillis() / 1000 * 1000 + TimeUnit.DAYS.toMillis(30);

    private static final String OID_SHA384_WITH_RSA = "1.2.840.113549.1.1.12";
    private static final String OID_ECDSA_WITH_SHA384 = "1.2.840.10045.4.3.3";
    private static final String OID_BASIC_CONSTRAINTS = "2.5.29.19";

    static final class Issued {
        final KeyPair keyPair;
        final X509Certificate certificate;

        Issued(KeyPair keyPair, X509Certificate certificate) {
            this.keyPair = keyPair;
            this.certificate = certificate;
        }
    }

    private TestCertificates() {
    }

    static KeyPair rsa3072() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(3072);
        return generator.generateKeyPair();
    }

    static KeyPair ecP384() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp384r1"));
        return generator.generateKeyPair();
    }

    static Issued rsaRoot() throws Exception {
        KeyPair keyPair = rsa3072();
        return new Issued(keyPair, issue(RSA_ROOT_SUBJECT, ROOT_SERIAL, keyPair, RSA_ROOT_SUBJECT, keyPair.getPrivate(), true, true));
    }

    static Issued rsaLeaf(Issued root) throws Exception {
        KeyPair keyPair = rsa3072();
        return new Issued(keyPair, issue(RSA_LEAF_SUBJECT, BigInteger.valueOf(0x10203040L), keyPair, RSA_ROOT_SUBJECT,
                root.keyPair.getPrivate(), true, false));
    }

    static Issued ecSelfSigned() throws Exception {
        return ecSelfSigned(EC_SUBJECT);
    }

    static Issued ecSelfSigned(String subject) throws Exception {
        KeyPair keyPair = ecP384();
        return new Issued(keyPair, issue(subject, BigInteger.valueOf(0x7f00), keyPair, subject, keyPair.getPrivate(), false, false));
    }

    private static X509Certificate issue(String subject, BigInteger serial, KeyPair subjectKeys, String issuer,
            PrivateKey issuerKey, boolean rsaSigner, boolean certificateAuthority) throws Exception {
        byte[] signatureAlgorithm = rsaSigner
                ? sequence(oid(OID_SHA384_WITH_RSA), new byte[] { 0x05, 0x00 })
                : sequence(oid(OID_ECDSA_WITH_SHA384));
        long now = System.currentTimeMillis();
        byte[] basicConstraintsCa = sequence(oid(OID_BASIC_CONSTRAINTS), new byte[] { 0x01, 0x01, (byte) 0xff },
                tlv(0x04, sequence(new byte[] { 0x01, 0x01, (byte) 0xff })));
        byte[] tbs = sequence(
                tlv(0xa0, integer(BigInteger.valueOf(2))),
                integer(serial),
                signatureAlgorithm,
                name(issuer),
                sequence(utcTime(new Date(now - TimeUnit.DAYS.toMillis(1))), utcTime(new Date(NOT_AFTER_MILLIS))),
                name(subject),
                subjectKeys.getPublic().getEncoded(),
                certificateAuthority ? tlv(0xa3, sequence(basicConstraintsCa)) : new byte[0]);

        Signature signer = Signature.getInstance(rsaSigner ? "SHA384withRSA" : "SHA384withECDSA");
        signer.initSign(issuerKey);
        signer.update(tbs);
        byte[] signature = signer.sign();

        byte[] bitString = new byte[signature.length + 1];
        System.arraycopy(signature, 0, bitString, 1, signature.length);
        byte[] der = sequence(tbs, signatureAlgorithm, tlv(0x03, bitString));
        return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(der));
    }

    // Takes an RFC 2253 string with the most specific RDN first and encodes it in DER order, most general first.
    private static byte[] name(String rfc2253) {
        String[] rdns = rfc2253.split(",");
        byte[][] encoded = new byte[rdns.length][];
        for (int i = 0; i < rdns.length; i++) {
            String[] attributes = rdns[rdns.length - 1 - i].split("\\+");
            byte[][] attributeValues = new byte[attributes.length][];
            for (int j = 0; j < attributes.length; j++) {
                String[] typeAndValue = attributes[j].split("=", 2);
                byte[] value = "C".equals(typeAndValue[0])
                        ? tlv(0x13, typeAndValue[1].getBytes(StandardCharsets.US_ASCII))
                        : tlv(0x0c, typeAndValue[1].getBytes(StandardCharsets.UTF_8));
                attributeValues[j] = sequence(oid(attributeOid(typeAndValue[0])), value);
            }
            encoded[i] = tlv(0x31, attributeValues);
        }
        return sequence(encoded);
    }

    private static String attributeOid(String type) {
        if ("CN".equals(type)) {
            return "2.5.4.3";
        } else if ("C".equals(type)) {
            return "2.5.4.6";
        } else if ("L".equals(type)) {
            return "2.5.4.7";
        } else if ("ST".equals(type)) {
            return "2.5.4.8";
        } else if ("O".equals(type)) {
            return "2.5.4.10";
        } else if ("OU".equals(type)) {
            return "2.5.4.11";
        } else if ("UID".equals(type)) {
            return "0.9.2342.19200300.100.1.1";
        }
        if (type.matches("\\d+(\\.\\d+)+")) {
            return type;
        }
        throw new IllegalArgumentException(type);
    }

    private static byte[] utcTime(Date date) {
        SimpleDateFormat format = new SimpleDateFormat("yyMMddHHmmss'Z'");
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return tlv(0x17, format.format(date).getBytes(StandardCharsets.US_ASCII));
    }

    private static byte[] integer(BigInteger value) {
        return tlv(0x02, value.toByteArray());
    }

    private static byte[] oid(String dotted) {
        String[] arcs = dotted.split("\\.");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(Integer.parseInt(arcs[0]) * 40 + Integer.parseInt(arcs[1]));
        for (int i = 2; i < arcs.length; i++) {
            long arc = Long.parseLong(arcs[i]);
            int groups = 1;
            while ((arc >> (7 * groups)) != 0) {
                groups++;
            }
            for (int group = groups - 1; group >= 0; group--) {
                int bits = (int) ((arc >> (7 * group)) & 0x7f);
                out.write(group == 0 ? bits : bits | 0x80);
            }
        }
        return tlv(0x06, out.toByteArray());
    }

    private static byte[] sequence(byte[]... parts) {
        return tlv(0x30, parts);
    }

    private static byte[] tlv(int tag, byte[]... parts) {
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            content.write(part, 0, part.length);
        }
        int length = content.size();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(tag);
        if (length < 0x80) {
            out.write(length);
        } else if (length < 0x100) {
            out.write(0x81);
            out.write(length);
        } else {
            out.write(0x82);
            out.write(length >> 8);
            out.write(length & 0xff);
        }
        byte[] bytes = content.toByteArray();
        out.write(bytes, 0, bytes.length);
        return out.toByteArray();
    }
}
