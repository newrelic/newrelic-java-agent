/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.sling;

import com.newrelic.api.agent.NewRelic;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

public class NewRelicOutputStreamWrapper extends ServletOutputStream {
    private final ServletOutputStream originalStream;
    private final AtomicBoolean hasInjected;

    /**
     * @param originalStream the stream to delegate to
     * @param hasInjected injection flag shared by every wrapper created for the same response, so the
     * script is written once even when the response hands out more than one wrapper. The flag is
     * kept in a weak-keyed cache, so it must not hold a reference to this wrapper, the stream, or the response.
     */
    public NewRelicOutputStreamWrapper(ServletOutputStream originalStream, AtomicBoolean hasInjected) {
        this.originalStream = originalStream;
        this.hasInjected = hasInjected;
    }

    @Override
    public boolean isReady() {
        return originalStream.isReady();
    }

    @Override
    public void setWriteListener(WriteListener writeListener) {
        originalStream.setWriteListener(writeListener);
    }

    @Override
    public void write(int b) throws IOException {
        if (hasInjected.get()) {
            originalStream.write(b);
            return;
        }
        byte[] singleByte = { (byte) b };
        writeThrough(singleByte, 0, 1);
    }

    @Override
    public void write(byte[] b) throws IOException {
        write(b, 0, b.length);
    }

    @Override
    public void write(byte[] b, int off, int len) throws IOException {
        if (hasInjected.get()) {
            originalStream.write(b, off, len);
            return;
        }
        writeThrough(b, off, len);
    }

    /**
     * Scans the incoming data for a <head> tag and injects the browser monitoring script
     * immediately after it. All data passes directly to the underlying stream. The shared
     * hasInjected flag is claimed with compareAndSet so only one writer injects the script; once it
     * is set the public write() overrides skip this method entirely.
     */
    private void writeThrough(byte[] b, int off, int len) throws IOException {
        String data = new String(b, off, len, StandardCharsets.ISO_8859_1);

        int idx = data.indexOf("<head>");
        if (idx < 0) {
            idx = data.indexOf("<HEAD>");
        }

        if (idx >= 0 && hasInjected.compareAndSet(false, true)) {
            int headEnd = idx + 6;
            originalStream.write(data.substring(0, headEnd).getBytes(StandardCharsets.ISO_8859_1));
            String scriptPayload = NewRelic.getBrowserTimingHeader();
            if (scriptPayload != null && !scriptPayload.isEmpty()) {
                originalStream.write(scriptPayload.getBytes(StandardCharsets.ISO_8859_1));
                SlingUtils.logTransactionDetails();
            }
            if (headEnd < data.length()) {
                originalStream.write(data.substring(headEnd).getBytes(StandardCharsets.ISO_8859_1));
            }
        } else {
            // Write original bytes directly — no re-encoding
            originalStream.write(b, off, len);
        }
    }

    @Override
    public void flush() throws IOException {
        originalStream.flush();
    }

    @Override
    public void close() throws IOException {
        originalStream.close();
    }

    boolean hasInjected() {
        return hasInjected.get();
    }
}