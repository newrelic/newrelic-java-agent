/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "leave-me-alone" }, configName = "custom_events_disabled.yml")
public class TlsEventsCustomEventsDisabledTest {

    @Test
    public void disabledCustomEventsRecordNothing() throws Exception {
        TlsTestSupport.reset();
        TestCertificates.Issued certificate = TestCertificates.ecSelfSigned();
        try (TlsTestSupport.Server server = new TlsTestSupport.Server(certificate, certificate.certificate)) {
            TlsTestSupport.handshake(server.port(), "TLSv1.2", new TlsTestSupport.ChainTrustManager(certificate.certificate));
        }

        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CONNECTION_EVENT).isEmpty());
        assertTrue(TlsTestSupport.flushAndGet(TlsEvents.CERTIFICATE_EVENT).isEmpty());
    }
}
