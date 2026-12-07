/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling;

import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.nr.agent.instrumentation.sling.fake.RecordingOutputStream;
import com.nr.agent.instrumentation.sling.fake.RecordingPrintWriter;
import com.nr.agent.instrumentation.sling.fake.StubResponse;
import com.nr.agent.instrumentation.sling.fake.TransactionRunner;
import jakarta.servlet.ServletResponse;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

/**
 * Containers such as Tomcat recycle the same response object for many requests. The injection state must follow
 * the transaction, not the response, or only the first request served by a recycled response gets the script.
 * These tests do not run inside a transaction so they can control the transactions themselves.
 */
@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "jakarta.servlet", "com.nr.agent.instrumentation.sling.fake" })
public class ServletResponseReuseTest {
    private static final String PAGE_FRAGMENT = "x<head>y";
    private static final String HEAD_PART = "x<head>";
    private static final String REMAINDER_PART = "y";

    @Test
    public void getWriter_onRecycledResponse_injectsInEachTransaction() throws Throwable {
        RecordingPrintWriter container = new RecordingPrintWriter();
        final ServletResponse recycledResponse = StubResponse.html(container);

        for (int request = 0; request < 3; request++) {
            TransactionRunner.run(new TransactionRunner.Body() {
                @Override
                public void run() throws Throwable {
                    recycledResponse.getWriter().write(PAGE_FRAGMENT);
                }
            });
        }

        assertEquals(Arrays.asList(HEAD_PART, REMAINDER_PART, HEAD_PART, REMAINDER_PART, HEAD_PART, REMAINDER_PART),
                container.writes());
    }

    @Test
    public void getOutputStream_onRecycledResponse_injectsInEachTransaction() throws Throwable {
        RecordingOutputStream container = new RecordingOutputStream();
        final ServletResponse recycledResponse = StubResponse.html(container);

        for (int request = 0; request < 3; request++) {
            TransactionRunner.run(new TransactionRunner.Body() {
                @Override
                public void run() throws Throwable {
                    recycledResponse.getOutputStream().write(PAGE_FRAGMENT.getBytes());
                }
            });
        }

        assertEquals(Arrays.asList(HEAD_PART, REMAINDER_PART, HEAD_PART, REMAINDER_PART, HEAD_PART, REMAINDER_PART),
                container.writes());
    }

    @Test
    public void getWriter_withinOneTransaction_injectsOnceEvenWhenCalledRepeatedly() throws Throwable {
        RecordingPrintWriter container = new RecordingPrintWriter();
        final ServletResponse response = StubResponse.html(container);

        TransactionRunner.run(new TransactionRunner.Body() {
            @Override
            public void run() throws Throwable {
                response.getWriter().write(PAGE_FRAGMENT);
                response.getWriter().write(PAGE_FRAGMENT);
            }
        });

        assertEquals(Arrays.asList(HEAD_PART, REMAINDER_PART, PAGE_FRAGMENT), container.writes());
    }

    @Test
    public void getWriter_withoutTransaction_returnsContainerWriter() throws Exception {
        RecordingPrintWriter container = new RecordingPrintWriter();
        ServletResponse response = StubResponse.html(container);

        assertSame(container, response.getWriter());
    }

    @Test
    public void getOutputStream_withoutTransaction_returnsContainerStream() throws Exception {
        RecordingOutputStream container = new RecordingOutputStream();
        ServletResponse response = StubResponse.html(container);

        assertSame(container, response.getOutputStream());
    }
}
