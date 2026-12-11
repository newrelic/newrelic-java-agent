/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import org.junit.Test;

import javax.security.auth.x500.X500Principal;

import java.security.KeyPairGenerator;
import java.io.InputStream;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

public class CertificateAttributesTest {

    @Test
    public void goldenCertificateNameMatchesTheOtherAgents() throws Exception {
        X509Certificate certificate;
        try (InputStream pem = CertificateAttributesTest.class.getResourceAsStream("/golden-dn-cert.pem")) {
            certificate = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(pem);
        }
        assertEquals("OU=Dept+CN=localhost,O=Caf\u00e9,emailAddress=a@x.test,C=US",
                CertificateAttributes.name(certificate.getSubjectX500Principal()));
    }

    @Test
    public void unnamedAttributeInACertificateIsWrittenAsOidAndValue() throws Exception {
        X509Certificate certificate = TestCertificates.ecSelfSigned(TestCertificates.ORGANIZATION_IDENTIFIER_SUBJECT).certificate;

        assertEquals("CN=localhost,2.5.4.97=VATDE-1,O=Example Corp", CertificateAttributes.name(certificate.getSubjectX500Principal()));
    }

    @Test
    public void unnamedAttributesDecodeEveryDirectoryStringType() {
        assertEquals("CN=a,2.5.4.97=VATDE-1", name("CN=a,2.5.4.97=#130756415444452d31"));
        assertEquals("2.5.4.97=Caf\u00e9", name("2.5.4.97=#0c05436166c3a9"));
        assertEquals("2.5.4.97=ab", name("2.5.4.97=#16026162"));
        assertEquals("2.5.4.97=caf\u00e9", name("2.5.4.97=#1404636166e9"));
        assertEquals("2.5.4.97=A\u00e9", name("2.5.4.97=#1e04004100e9"));
        assertEquals("2.5.4.97=A\u00e9", name("2.5.4.97=#1c0800000041000000e9"));
    }

    @Test
    public void decodedValuesAreEscapedAndFollowedByTheNextAttribute() {
        assertEquals("2.5.4.97=a\\, b\\+c,CN=x", name("2.5.4.97=#0c06612c20622b63,CN=x"));
        assertEquals("2.5.4.97=\\ lead,CN=x", name("2.5.4.97=#0c05206c656164,CN=x"));
        assertEquals("2.5.4.97=\\#hash\\ ,CN=x", name("2.5.4.97=#0c06236861736820,CN=x"));
    }

    @Test
    public void equalsSignAndHashAreEscapedWhereverTheyAppearAsTheJdkDoes() {
        assertEquals("2.5.4.97=a\\=b\\#c,CN=x", name("2.5.4.97=#0c05613d622363,CN=x"));
        assertEquals("2.5.4.97=\\=\\#,CN=x", name("2.5.4.97=#0c023d23,CN=x"));
        // The JDK's own output for such a value in a named attribute, which is not decoded again.
        assertEquals("CN=x\\=\\#130141", name("CN=x\\=\\#130141"));
        assertEquals(new X500Principal("CN=x\\=\\#130141").getName(X500Principal.RFC2253),
                name("CN=x\\=\\#130141"));
    }

    @Test
    public void unnamedAttributeThatIsNotAStringKeepsTheHexForm() {
        assertEquals("CN=a,2.5.4.97=#020101", name("CN=a,2.5.4.97=#020101"));
        assertEquals("2.5.4.97=#0101ff", name("2.5.4.97=#0101ff"));
    }

    private static String name(String rfc2253) {
        return CertificateAttributes.name(new X500Principal(rfc2253));
    }

    @Test
    public void edwardsCurvesAreNamedFromTheEncodedKey() {
        assertEquals("Ed25519", CertificateAttributes.keyAlgorithm(encodedKey("EdDSA", 0x70)));
        assertEquals("Ed448", CertificateAttributes.keyAlgorithm(encodedKey("1.3.101.113", 0x71)));
        assertNull(CertificateAttributes.keySize(encodedKey("EdDSA", 0x70)));
    }

    @Test
    public void otherAlgorithmsUseTheRuntimeName() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("DSA");
        generator.initialize(1024);
        PublicKey dsa = generator.generateKeyPair().getPublic();
        assertEquals("DSA", CertificateAttributes.keyAlgorithm(dsa));
        assertNull(CertificateAttributes.keySize(dsa));
    }

    @Test
    public void serialNumberIsLowercaseHexWithoutLeadingZeros() throws Exception {
        assertEquals("abc", CertificateAttributes.serialNumber(TestCertificates.rsaRoot().certificate));
    }

    @Test
    public void stringsAreCappedAndNullsOmitted() {
        StringBuilder longValue = new StringBuilder();
        for (int i = 0; i < CertificateAttributes.MAX_STRING_LENGTH + 10; i++) {
            longValue.append('a');
        }
        Map<String, Object> event = new HashMap<>();
        CertificateAttributes.putIfPresent(event, "principalName", longValue.toString());
        CertificateAttributes.putIfPresent(event, "peerHostName", null);
        CertificateAttributes.putIfPresent(event, "keySize", 384);

        assertEquals(CertificateAttributes.MAX_STRING_LENGTH, ((String) event.get("principalName")).length());
        assertFalse(event.containsKey("peerHostName"));
        assertEquals(384, event.get("keySize"));
    }

    private static PublicKey encodedKey(final String algorithm, final int curve) {
        return new PublicKey() {
            @Override
            public String getAlgorithm() {
                return algorithm;
            }

            @Override
            public String getFormat() {
                return "X.509";
            }

            @Override
            public byte[] getEncoded() {
                byte[] spki = new byte[44];
                byte[] prefix = { 0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, (byte) curve, 0x03, 0x21, 0x00 };
                System.arraycopy(prefix, 0, spki, 0, prefix.length);
                return spki;
            }
        };
    }
}
