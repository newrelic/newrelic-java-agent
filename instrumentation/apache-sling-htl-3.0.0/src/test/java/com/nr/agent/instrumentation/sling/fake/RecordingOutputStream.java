/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling.fake;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Records every byte array handed to it as a String, one entry per write call. */
public class RecordingOutputStream extends ServletOutputStream {
    private final List<String> writes = new CopyOnWriteArrayList<>();

    @Override
    public void write(int b) {
        writes.add(String.valueOf((char) b));
    }

    @Override
    public void write(byte[] b) {
        write(b, 0, b.length);
    }

    @Override
    public void write(byte[] b, int off, int len) {
        writes.add(new String(b, off, len, StandardCharsets.ISO_8859_1));
    }

    @Override
    public boolean isReady() {
        return true;
    }

    @Override
    public void setWriteListener(WriteListener writeListener) {
    }

    public List<String> writes() {
        return writes;
    }
}
