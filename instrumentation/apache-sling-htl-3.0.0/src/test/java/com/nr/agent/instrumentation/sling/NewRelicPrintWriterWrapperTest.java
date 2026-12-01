/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling;

import org.junit.Before;
import org.junit.Test;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

public class NewRelicPrintWriterWrapperTest {
    private static final char[] CHARS_WITHOUT_HEAD_TAG = {'a', 'b', 'c', 'd', 'e', 'f', 'h', 'e', 'a', 'd'}; // no '<' or '>' so no <head> match
    private static final char[] CHARS_WITH_HEAD_TAG = {'a', 'b', 'c', 'd', 'e', 'f', '<', 'h', 'e', 'a', 'd', '>'};

    private PrintWriter mockWriter;
    private NewRelicPrintWriterWrapper wrapper;

    @Before
    public void setup() {
        mockWriter = mock(PrintWriter.class);
        wrapper = new NewRelicPrintWriterWrapper(mockWriter, new AtomicBoolean(false));
    }

    // All content passes through to the underlying writer immediately;
    // hasInjected stays false as long as no <head> tag appears.

    @Test
    public void writeString_withoutHeadTag_doesNotSetInjectedFlag() {
        wrapper.write("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz");
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void writeStringRange_withoutHeadTag_doesNotSetInjectedFlag() {
        wrapper.write("12345abc12345", 5, 3);
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void writeCharArray_withoutHeadTag_doesNotSetInjectedFlag() {
        wrapper.write(CHARS_WITHOUT_HEAD_TAG);
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void writeCharArrayRange_withoutHeadTag_doesNotSetInjectedFlag() {
        wrapper.write(CHARS_WITHOUT_HEAD_TAG, 1, 2);
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void writeInt_withoutHeadTag_doesNotSetInjectedFlag() {
        wrapper.write(65);
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void writeString_withHeadTag_setsInjectedFlag() {
        wrapper.write("zzzzzzzzzzzzz<head>zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz");
        verify(mockWriter, atLeastOnce()).write(anyString());
        assertTrue(wrapper.hasInjected());
    }

    @Test
    public void writeStringRange_withHeadTag_setsInjectedFlag() {
        wrapper.write("12345<head>c12345", 5, 12); // "<head>c12345"
        verify(mockWriter, atLeastOnce()).write(anyString());
        assertTrue(wrapper.hasInjected());
    }

    @Test
    public void writeCharArray_withHeadTag_setsInjectedFlag() {
        wrapper.write(CHARS_WITH_HEAD_TAG);
        verify(mockWriter, atLeastOnce()).write("abcdef<head>");
        assertTrue(wrapper.hasInjected());
    }

    @Test
    public void writeCharArrayRange_withHeadTag_setsInjectedFlag() {
        wrapper.write(CHARS_WITH_HEAD_TAG, 0, 12);
        verify(mockWriter, atLeastOnce()).write("abcdef<head>");
        assertTrue(wrapper.hasInjected());
    }

    // flush() and close() only delegate to the underlying writer and never write content.

    @Test
    public void flush_afterWriteWithoutHeadTag_delegatesAndLeavesFlagUnset() {
        wrapper.write("some content");
        wrapper.flush();

        verify(mockWriter, atLeastOnce()).write(anyString());
        verify(mockWriter).flush();
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void flush_afterInjection_delegatesWithoutWriting() {
        wrapper.write("before<head>after");
        reset(mockWriter);

        wrapper.flush();

        verify(mockWriter, never()).write(anyString());
        verify(mockWriter).flush();
    }

    @Test
    public void flush_beforeAnyWrite_delegatesWithoutWriting() {
        wrapper.flush();

        verify(mockWriter, never()).write(anyString());
        verify(mockWriter).flush();
    }

    @Test
    public void close_afterWriteWithoutHeadTag_delegatesAndLeavesFlagUnset() {
        wrapper.write("some content");
        wrapper.close();

        verify(mockWriter, atLeastOnce()).write(anyString());
        verify(mockWriter).close();
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void close_afterInjection_delegatesWithoutWriting() {
        wrapper.write("before<head>after");
        reset(mockWriter);

        wrapper.close();

        verify(mockWriter, never()).write(anyString());
        verify(mockWriter).close();
    }

    @Test
    public void close_beforeAnyWrite_delegatesWithoutWriting() {
        wrapper.close();

        verify(mockWriter, never()).write(anyString());
        verify(mockWriter).close();
    }

    // Several wrappers can be handed out for one response; they share a single injected flag.

    @Test
    public void write_whenFlagAlreadySetByAnotherWrapper_passesDataThroughUnchanged() {
        NewRelicPrintWriterWrapper wrapper = new NewRelicPrintWriterWrapper(mockWriter, new AtomicBoolean(true));

        wrapper.write("x<head>y");

        verify(mockWriter).write("x<head>y");
        verify(mockWriter, never()).write("x<head>");
        verify(mockWriter, never()).write("y");
    }

    @Test
    public void write_withTwoWrappersSharingFlag_injectsOnlyThroughTheFirstToSeeHead() {
        AtomicBoolean sharedFlag = new AtomicBoolean(false);
        NewRelicPrintWriterWrapper first = new NewRelicPrintWriterWrapper(mockWriter, sharedFlag);
        NewRelicPrintWriterWrapper second = new NewRelicPrintWriterWrapper(mockWriter, sharedFlag);

        second.write("x<head>y");
        first.write("x<head>y");

        // The injecting path splits the data after the head tag; the pass-through path writes it whole.
        verify(mockWriter).write("x<head>");
        verify(mockWriter).write("y");
        verify(mockWriter).write("x<head>y");
        assertTrue(first.hasInjected());
        assertTrue(second.hasInjected());
    }

    @Test
    public void write_withoutHeadTagOnOneWrapper_leavesSharedFlagForTheOtherToClaim() {
        AtomicBoolean sharedFlag = new AtomicBoolean(false);
        NewRelicPrintWriterWrapper first = new NewRelicPrintWriterWrapper(mockWriter, sharedFlag);
        NewRelicPrintWriterWrapper second = new NewRelicPrintWriterWrapper(mockWriter, sharedFlag);

        first.write("<html>");
        assertFalse(second.hasInjected());
        second.write("x<head>y");

        verify(mockWriter).write("x<head>");
        assertTrue(first.hasInjected());
    }

    @Test
    public void write_withConcurrentWrappersSharingFlag_exactlyOneInjects() throws Exception {
        int threads = 8;
        AtomicBoolean sharedFlag = new AtomicBoolean(false);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final NewRelicPrintWriterWrapper wrapper = new NewRelicPrintWriterWrapper(mockWriter, sharedFlag);
                futures.add(executor.submit(new Runnable() {
                    @Override
                    public void run() {
                        ready.countDown();
                        try {
                            start.await();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                        wrapper.write("x<head>y");
                    }
                }));
            }
            ready.await();
            start.countDown();
            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        verify(mockWriter, times(1)).write("x<head>");
        verify(mockWriter, times(1)).write("y");
        verify(mockWriter, times(threads - 1)).write("x<head>y");
    }
}
