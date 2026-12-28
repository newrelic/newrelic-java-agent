/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package javax.net.ssl;

import com.newrelic.api.agent.weaver.MatchType;
import com.newrelic.api.agent.weaver.Weave;
import com.newrelic.api.agent.weaver.Weaver;
import com.nr.agent.instrumentation.tls.TlsEvents;

import java.net.Socket;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;

@Weave(type = MatchType.BaseClass, originalName = "javax.net.ssl.X509ExtendedTrustManager")
public abstract class X509ExtendedTrustManager_Instrumentation {

    public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
        boolean outermost = TlsEvents.enterTrustCheck();
        try {
            Weaver.callOriginal();
        } finally {
            TlsEvents.exitTrustCheck();
        }
        if (outermost) {
            TlsEvents.recordTrustedServer(socket, chain);
        }
    }

    public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
        boolean outermost = TlsEvents.enterTrustCheck();
        try {
            Weaver.callOriginal();
        } finally {
            TlsEvents.exitTrustCheck();
        }
        if (outermost) {
            TlsEvents.recordTrustedServer(engine, chain);
        }
    }
}
