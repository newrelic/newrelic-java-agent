/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.nr.agent.instrumentation.sling.fake.RecordingOutputStream;
import com.nr.agent.instrumentation.sling.fake.RecordingPrintWriter;
import com.nr.agent.instrumentation.sling.fake.StubResponse;
import com.nr.agent.instrumentation.sling.fake.TransactionRunner;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.ServletResponseWrapper;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.Description;
import org.junit.runner.RunWith;
import org.junit.runners.model.Statement;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "jakarta.servlet", "com.nr.agent.instrumentation.sling.fake" })
public class ServletResponseWeaveTest {
    // The wrapper that injects splits the data at the end of the head tag into two writes;
    // a wrapper that only passes data through writes it in a single call.
    private static final String PAGE_FRAGMENT = "x<head>y";
    private static final String HEAD_PART = "x<head>";
    private static final String REMAINDER_PART = "y";

    // The injection state belongs to the current transaction, so every test runs inside one.
    @Rule
    public final TestRule inTransaction = new TestRule() {
        @Override
        public Statement apply(final Statement base, Description description) {
            return new Statement() {
                @Override
                public void evaluate() throws Throwable {
                    TransactionRunner.run(new TransactionRunner.Body() {
                        @Override
                        public void run() throws Throwable {
                            base.evaluate();
                        }
                    });
                }
            };
        }
    };

    private static SlingUtils.SlingWrapperStateHolder currentState() {
        return SlingUtils.getFromStateCache(AgentBridge.getAgent().getTransaction(false).getAgentAttributes());
    }

    private static boolean isAgentWrapper(PrintWriter writer) {
        // Class name comparison, as in the weave class, because of classloader isolation.
        return SlingUtils.PRINT_WRITER_CLASS_NAME.equals(writer.getClass().getName());
    }

    private static boolean isAgentWrapper(ServletOutputStream stream) {
        return SlingUtils.OUTPUT_STREAM_CLASS_NAME.equals(stream.getClass().getName());
    }

    // PrintWriter

    @Test
    public void getWriter_onInnermostHtmlResponse_returnsAgentWrapper() throws IOException {
        ServletResponse inner = StubResponse.html(new PrintWriter(new StringWriter()));

        assertTrue(isAgentWrapper(inner.getWriter()));
    }

    @Test
    public void getWriter_onNonHtmlResponse_returnsContainerWriter() throws IOException {
        PrintWriter containerWriter = new PrintWriter(new StringWriter());
        ServletResponse inner = new StubResponse("application/json", containerWriter, null);

        assertSame(containerWriter, inner.getWriter());
        assertNull(currentState());
    }

    @Test
    public void getWriter_onOuterLayerBeforeInjection_returnsAgentWrapper() throws IOException {
        ServletResponse outer = new ServletResponseWrapper(StubResponse.html(new PrintWriter(new StringWriter())));

        assertTrue(isAgentWrapper(outer.getWriter()));
    }

    @Test
    public void getWriter_onInnermostResponseAfterInjection_stillReturnsAgentWrapper() throws IOException {
        ServletResponse inner = StubResponse.html(new PrintWriter(new StringWriter()));
        inner.getWriter().write("<html><head>");

        // Outer layers rely on recognizing the wrapper, so the raw writer is never handed back.
        assertTrue(isAgentWrapper(inner.getWriter()));
    }

    @Test
    public void getWriter_calledTwiceBeforeHead_injectsOnce() throws IOException {
        RecordingPrintWriter container = new RecordingPrintWriter();
        ServletResponse inner = StubResponse.html(container);

        PrintWriter first = inner.getWriter();
        PrintWriter second = inner.getWriter();
        second.write(PAGE_FRAGMENT);
        first.write(PAGE_FRAGMENT);

        assertEquals(Arrays.asList(HEAD_PART, REMAINDER_PART, PAGE_FRAGMENT), container.writes());
    }

    @Test
    public void getWriter_throughOuterAndInnerLayers_injectsOnce() throws IOException {
        RecordingPrintWriter container = new RecordingPrintWriter();
        ServletResponse inner = StubResponse.html(container);
        ServletResponse outer = new ServletResponseWrapper(inner);

        outer.getWriter().write(PAGE_FRAGMENT);
        inner.getWriter().write(PAGE_FRAGMENT);

        assertEquals(Arrays.asList(HEAD_PART, REMAINDER_PART, PAGE_FRAGMENT), container.writes());
    }

    @Test
    public void getWriter_onOuterLayerAfterInnerLayerInjected_injectsOnce() throws IOException {
        RecordingPrintWriter container = new RecordingPrintWriter();
        ServletResponse inner = StubResponse.html(container);
        ServletResponse outer = new ServletResponseWrapper(inner);

        // The inner layer sees the first <head> and injects.
        inner.getWriter().write(PAGE_FRAGMENT);
        // A later caller goes through the outer layer, which must not inject a second time.
        PrintWriter laterWriter = outer.getWriter();
        laterWriter.write(PAGE_FRAGMENT);

        assertTrue(isAgentWrapper(laterWriter));
        assertEquals(Arrays.asList(HEAD_PART, REMAINDER_PART, PAGE_FRAGMENT), container.writes());
    }

    // ServletOutputStream

    @Test
    public void getOutputStream_onInnermostHtmlResponse_returnsAgentWrapper() throws IOException {
        ServletResponse inner = StubResponse.html(new RecordingOutputStream());

        assertTrue(isAgentWrapper(inner.getOutputStream()));
    }

    @Test
    public void getOutputStream_onNonHtmlResponse_returnsContainerStream() throws IOException {
        RecordingOutputStream containerStream = new RecordingOutputStream();
        ServletResponse inner = new StubResponse("application/json", null, containerStream);

        assertSame(containerStream, inner.getOutputStream());
        assertNull(currentState());
    }

    @Test
    public void getOutputStream_calledTwiceBeforeHead_injectsOnce() throws IOException {
        RecordingOutputStream container = new RecordingOutputStream();
        ServletResponse inner = StubResponse.html(container);

        ServletOutputStream first = inner.getOutputStream();
        ServletOutputStream second = inner.getOutputStream();
        second.write(PAGE_FRAGMENT.getBytes());
        first.write(PAGE_FRAGMENT.getBytes());

        assertEquals(Arrays.asList(HEAD_PART, REMAINDER_PART, PAGE_FRAGMENT), container.writes());
    }

    @Test
    public void getOutputStream_throughOuterAndInnerLayers_injectsOnce() throws IOException {
        RecordingOutputStream container = new RecordingOutputStream();
        ServletResponse inner = StubResponse.html(container);
        ServletResponse outer = new ServletResponseWrapper(inner);

        outer.getOutputStream().write(PAGE_FRAGMENT.getBytes());
        inner.getOutputStream().write(PAGE_FRAGMENT.getBytes());

        assertEquals(Arrays.asList(HEAD_PART, REMAINDER_PART, PAGE_FRAGMENT), container.writes());
    }

    @Test
    public void getOutputStream_onInnermostResponseAfterInjection_stillReturnsAgentWrapper() throws IOException {
        ServletResponse inner = StubResponse.html(new RecordingOutputStream());
        inner.getOutputStream().write(PAGE_FRAGMENT.getBytes());

        assertTrue(isAgentWrapper(inner.getOutputStream()));
    }
}
