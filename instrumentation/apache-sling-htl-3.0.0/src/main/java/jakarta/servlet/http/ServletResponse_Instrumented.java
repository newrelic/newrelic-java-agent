/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package jakarta.servlet.http;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.weaver.MatchType;
import com.newrelic.api.agent.weaver.Weave;
import com.newrelic.api.agent.weaver.Weaver;
import com.nr.agent.instrumentation.sling.NewRelicOutputStreamWrapper;
import com.nr.agent.instrumentation.sling.NewRelicPrintWriterWrapper;
import com.nr.agent.instrumentation.sling.SlingUtils;
import jakarta.servlet.ServletOutputStream;

import java.io.PrintWriter;
import java.util.logging.Level;

import static com.nr.agent.instrumentation.sling.SlingUtils.BROWSER_MONITORING_CONFIG_KEY;
import static com.nr.agent.instrumentation.sling.SlingUtils.HTML_MIME_TYPE;

@Weave(originalName = "jakarta.servlet.ServletResponse", type = MatchType.Interface)
public abstract class ServletResponse_Instrumented {
    public PrintWriter getWriter() {
        PrintWriter originalPrintWriter = Weaver.callOriginal();
        boolean browserMonitoringEnabled = NewRelic.getAgent().getConfig()
                .getValue(BROWSER_MONITORING_CONFIG_KEY, Boolean.TRUE);

        if (browserMonitoringEnabled) {
            String contentType = getContentType();

            if (contentType != null && contentType.startsWith(HTML_MIME_TYPE)) {
                if (originalPrintWriter.getClass().getName().equals(SlingUtils.PRINT_WRITER_CLASS_NAME)) {
                    // Sling wraps the response for includes; the delegate response's getWriter()
                    // has already returned a NewRelicPrintWriterWrapper. Reuse it to avoid
                    // creating another layer of wrapping. String comparison is used instead of
                    // instanceof because OSGi classloader isolation can cause instanceof to return
                    // false even when the class name matches.
                    return originalPrintWriter;
                }

                SlingUtils.SlingWrapperStateHolder state = SlingUtils.getCurrentStateHolder();
                if (state == null) {
                    // No transaction, so there is no browser monitoring script to inject.
                    return originalPrintWriter;
                }

                // The innermost response returns the container's own writer on every call and knows nothing
                // about our wrapper, so each call wraps it again. The injected flag belongs to the transaction
                // and is shared so the script is written once, and a wrapper whose script is already injected
                // only passes writes through.
                // The raw writer is never returned after wrapping so that outer Sling layers always recognize
                // the wrapper above and do not wrap again with a flag of their own.
                AgentBridge.getAgent().getLogger().log(Level.FINEST,
                        "[Sling-BrowserMonitoring] Wrapping PrintWriter: response={0}, writer={1}",
                        this.getClass().getName(), originalPrintWriter.getClass().getName());

                return new NewRelicPrintWriterWrapper(originalPrintWriter, state.printWriterInjected);
            }
        }

        return originalPrintWriter;
    }

    public ServletOutputStream getOutputStream() {
        ServletOutputStream originalOutputStream = Weaver.callOriginal();
        boolean browserMonitoringEnabled = NewRelic.getAgent().getConfig()
                .getValue(BROWSER_MONITORING_CONFIG_KEY, Boolean.TRUE);

        if (browserMonitoringEnabled) {
            String contentType = getContentType();

            if (contentType != null && contentType.startsWith(HTML_MIME_TYPE)) {
                if (originalOutputStream.getClass().getName().equals(SlingUtils.OUTPUT_STREAM_CLASS_NAME)) {
                    // Same OSGi classloader reasoning as getWriter() above.
                    return originalOutputStream;
                }

                SlingUtils.SlingWrapperStateHolder state = SlingUtils.getCurrentStateHolder();
                if (state == null) {
                    return originalOutputStream;
                }

                // Same as getWriter(): each call wraps the container's stream, and the raw stream is never returned.
                AgentBridge.getAgent().getLogger().log(Level.FINEST,
                        "[Sling-BrowserMonitoring] Wrapping OutputStream: response={0}, stream={1}",
                        this.getClass().getName(), originalOutputStream.getClass().getName());
                return new NewRelicOutputStreamWrapper(originalOutputStream, state.outputStreamInjected);
            }
        }

        return originalOutputStream;
    }

    public void setContentLength(int len) {
        String contentType = this.getContentType();

        // For HTML, our injection changes the payload size so suppress Content-Length
        // to force a chunked transfer encoding.
        if (NewRelic.getAgent().getConfig()
                .getValue(BROWSER_MONITORING_CONFIG_KEY, Boolean.TRUE) &&
                contentType != null && contentType.startsWith(HTML_MIME_TYPE)) {
            AgentBridge.getAgent().getLogger().log(Level.FINEST,
                    "[Sling-BrowserMonitoring] Suppressing setContentLength({0}) for content-type={1}, response={2}",
                    len, contentType, this.getClass().getName());
            return;
        }

        Weaver.callOriginal();
    }

    public void setContentLengthLong(long len) {
        String contentType = this.getContentType();

        if (NewRelic.getAgent().getConfig()
                .getValue(BROWSER_MONITORING_CONFIG_KEY, Boolean.TRUE) &&
                contentType != null && contentType.startsWith(HTML_MIME_TYPE)) {
            AgentBridge.getAgent().getLogger().log(Level.FINEST,
                    "[Sling-BrowserMonitoring] Suppressing setContentLengthLong({0}) for content-type={1}, response={2}",
                    len, contentType, this.getClass().getName());
            return;
        }

        Weaver.callOriginal();
    }

    public abstract String getContentType();
}