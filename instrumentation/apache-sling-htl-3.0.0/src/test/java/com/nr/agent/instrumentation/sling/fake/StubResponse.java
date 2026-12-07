/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling.fake;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.ServletResponse;

import java.io.PrintWriter;
import java.util.Locale;

/**
 * Stands in for a container's innermost response. Like a real container it returns the same
 * writer and stream on every call and knows nothing about the agent's wrappers.
 */
public class StubResponse implements ServletResponse {
    private final String contentType;
    private final PrintWriter writer;
    private final ServletOutputStream outputStream;

    public StubResponse(String contentType, PrintWriter writer, ServletOutputStream outputStream) {
        this.contentType = contentType;
        this.writer = writer;
        this.outputStream = outputStream;
    }

    public static StubResponse html(PrintWriter writer) {
        return new StubResponse("text/html", writer, null);
    }

    public static StubResponse html(ServletOutputStream outputStream) {
        return new StubResponse("text/html", null, outputStream);
    }

    @Override
    public PrintWriter getWriter() {
        return writer;
    }

    @Override
    public ServletOutputStream getOutputStream() {
        return outputStream;
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public String getCharacterEncoding() {
        return "UTF-8";
    }

    @Override
    public void setCharacterEncoding(String charset) {
    }

    @Override
    public void setContentLength(int len) {
    }

    @Override
    public void setContentLengthLong(long len) {
    }

    @Override
    public void setContentType(String type) {
    }

    @Override
    public void setBufferSize(int size) {
    }

    @Override
    public int getBufferSize() {
        return 0;
    }

    @Override
    public void flushBuffer() {
    }

    @Override
    public void resetBuffer() {
    }

    @Override
    public boolean isCommitted() {
        return false;
    }

    @Override
    public void reset() {
    }

    @Override
    public void setLocale(Locale loc) {
    }

    @Override
    public Locale getLocale() {
        return Locale.ENGLISH;
    }
}
