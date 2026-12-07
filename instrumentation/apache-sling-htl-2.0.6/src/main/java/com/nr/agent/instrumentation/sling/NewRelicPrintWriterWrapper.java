/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling;

import com.newrelic.api.agent.NewRelic;

import java.io.PrintWriter;
import java.util.concurrent.atomic.AtomicBoolean;

public class NewRelicPrintWriterWrapper extends PrintWriter {
    private final PrintWriter originalWriter;
    private final AtomicBoolean hasInjected;

    /**
     * @param originalWriter the writer to delegate to
     * @param hasInjected injection flag shared by every wrapper created for the same response, so the
     * script is written once even when the response hands out more than one wrapper. The flag is
     * kept in a weak-keyed cache, so it must not hold a reference to this wrapper, the writer, or the response.
     */
    public NewRelicPrintWriterWrapper(PrintWriter originalWriter, AtomicBoolean hasInjected) {
        super(originalWriter);
        this.originalWriter = originalWriter;
        this.hasInjected = hasInjected;
    }

    @Override
    public void write(char[] charBuf) {
        write(charBuf, 0, charBuf.length);
    }

    @Override
    public void write(char[] charBuf, int off, int len) {
        if (hasInjected.get()) {
            originalWriter.write(charBuf, off, len);
            return;
        }
        writeThrough(new String(charBuf, off, len));
    }

    @Override
    public void write(int c) {
        if (hasInjected.get()) {
            originalWriter.write(c);
            return;
        }
        writeThrough(String.valueOf((char) c));
    }

    @Override
    public void write(String str) {
        if (hasInjected.get()) {
            originalWriter.write(str);
            return;
        }
        writeThrough(str);
    }

    @Override
    public void write(String str, int off, int len) {
        if (hasInjected.get()) {
            originalWriter.write(str, off, len);
            return;
        }
        writeThrough(str.substring(off, off + len));
    }

    /**
     * Scans the incoming data for a <head> tag and injects the browser monitoring script
     * immediately after it. All data passes directly to the underlying writer. The shared
     * hasInjected flag is claimed with compareAndSet so only one writer injects the script; once it
     * is set the public write() overrides skip this method entirely.
     */
    private void writeThrough(String data) {
        int idx = data.indexOf("<head>");
        if (idx < 0) {
            idx = data.indexOf("<HEAD>");
        }

        if (idx >= 0 && hasInjected.compareAndSet(false, true)) {
            int headEnd = idx + 6;
            originalWriter.write(data.substring(0, headEnd));
            String scriptPayload = NewRelic.getBrowserTimingHeader();
            if (scriptPayload != null && !scriptPayload.isEmpty()) {
                originalWriter.write(scriptPayload);
                SlingUtils.logTransactionDetails();
            }

            if (headEnd < data.length()) {
                originalWriter.write(data.substring(headEnd));
            }
        } else {
            originalWriter.write(data);
        }
    }

    boolean hasInjected() {
        return hasInjected.get();
    }
}