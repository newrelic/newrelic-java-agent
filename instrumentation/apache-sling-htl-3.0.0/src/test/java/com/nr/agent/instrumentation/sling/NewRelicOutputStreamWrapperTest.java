/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling;

import jakarta.servlet.ServletOutputStream;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// Test creation was AI assisted
public class NewRelicOutputStreamWrapperTest {
    private ServletOutputStream mockStream;
    private NewRelicOutputStreamWrapper wrapper;

    @Before
    public void setup() {
        mockStream = mock(ServletOutputStream.class);
        wrapper = new NewRelicOutputStreamWrapper(mockStream, new AtomicBoolean(false));
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }

    // All content passes through immediately; hasInjected stays false when no <head> appears.

    @Test
    public void writeBytes_withoutHeadTag_doesNotSetInjectedFlag() throws IOException {
        wrapper.write(bytes("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"));
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void writeBytesRange_withoutHeadTag_doesNotSetInjectedFlag() throws IOException {
        wrapper.write(bytes("12345abc12345"), 5, 3);
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void writeInt_withoutHeadTag_doesNotSetInjectedFlag() throws IOException {
        wrapper.write(65); // 'A'
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void writeBytes_withHeadTag_setsInjectedFlag() throws IOException {
        wrapper.write(bytes("zzzzzzzzzzzzz<head>zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"));
        verify(mockStream, atLeastOnce()).write(any(byte[].class));
        assertTrue(wrapper.hasInjected());
    }

    @Test
    public void writeBytesRange_withHeadTag_setsInjectedFlag() throws IOException {
        wrapper.write(bytes("12345<head>c12345"), 5, 12); // "<head>c12345"
        verify(mockStream, atLeastOnce()).write(any(byte[].class));
        assertTrue(wrapper.hasInjected());
    }

    // flush() and close() only delegate to the underlying stream and never write content.

    @Test
    public void flush_afterWriteWithoutHeadTag_delegatesAndLeavesFlagUnset() throws IOException {
        wrapper.write(bytes("some content"));
        wrapper.flush();

        verify(mockStream, atLeastOnce()).write(any(byte[].class), anyInt(), anyInt());
        verify(mockStream).flush();
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void flush_afterInjection_delegatesWithoutWriting() throws IOException {
        wrapper.write(bytes("before<head>after")); // triggers injection
        reset(mockStream);

        wrapper.flush();

        verify(mockStream, never()).write(any(byte[].class));
        verify(mockStream, never()).write(any(byte[].class), anyInt(), anyInt());
        verify(mockStream).flush();
    }

    @Test
    public void flush_beforeAnyWrite_delegatesWithoutWriting() throws IOException {
        wrapper.flush();

        verify(mockStream, never()).write(any(byte[].class));
        verify(mockStream).flush();
    }

    @Test
    public void close_afterWriteWithoutHeadTag_delegatesAndLeavesFlagUnset() throws IOException {
        wrapper.write(bytes("some content"));
        wrapper.close();

        verify(mockStream, atLeastOnce()).write(any(byte[].class), anyInt(), anyInt());
        verify(mockStream).close();
        assertFalse(wrapper.hasInjected());
    }

    @Test
    public void close_afterInjection_delegatesWithoutWriting() throws IOException {
        wrapper.write(bytes("before<head>after")); // triggers injection
        reset(mockStream);

        wrapper.close();

        verify(mockStream, never()).write(any(byte[].class));
        verify(mockStream, never()).write(any(byte[].class), anyInt(), anyInt());
        verify(mockStream).close();
    }

    @Test
    public void close_beforeAnyWrite_delegatesWithoutWriting() throws IOException {
        wrapper.close();

        verify(mockStream, never()).write(any(byte[].class));
        verify(mockStream).close();
    }

    // Several wrappers can be handed out for one response; they share a single injected flag.

    @Test
    public void write_whenFlagAlreadySetByAnotherWrapper_passesDataThroughUnchanged() throws IOException {
        NewRelicOutputStreamWrapper wrapper = new NewRelicOutputStreamWrapper(mockStream, new AtomicBoolean(true));
        byte[] data = bytes("x<head>y");

        wrapper.write(data);

        verify(mockStream).write(aryEq(data), eq(0), eq(data.length));
        verify(mockStream, never()).write(aryEq(bytes("x<head>")));
        verify(mockStream, never()).write(aryEq(bytes("y")));
    }

    @Test
    public void write_withTwoWrappersSharingFlag_injectsOnlyThroughTheFirstToSeeHead() throws IOException {
        AtomicBoolean sharedFlag = new AtomicBoolean(false);
        NewRelicOutputStreamWrapper first = new NewRelicOutputStreamWrapper(mockStream, sharedFlag);
        NewRelicOutputStreamWrapper second = new NewRelicOutputStreamWrapper(mockStream, sharedFlag);
        byte[] data = bytes("x<head>y");

        second.write(data);
        first.write(data);

        // The injecting path splits the data after the head tag; the pass-through path writes it whole.
        verify(mockStream).write(aryEq(bytes("x<head>")));
        verify(mockStream).write(aryEq(bytes("y")));
        verify(mockStream).write(aryEq(data), eq(0), eq(data.length));
        assertTrue(first.hasInjected());
        assertTrue(second.hasInjected());
    }

    @Test
    public void write_withoutHeadTagOnOneWrapper_leavesSharedFlagForTheOtherToClaim() throws IOException {
        AtomicBoolean sharedFlag = new AtomicBoolean(false);
        NewRelicOutputStreamWrapper first = new NewRelicOutputStreamWrapper(mockStream, sharedFlag);
        NewRelicOutputStreamWrapper second = new NewRelicOutputStreamWrapper(mockStream, sharedFlag);

        first.write(bytes("<html>"));
        assertFalse(second.hasInjected());
        second.write(bytes("x<head>y"));

        verify(mockStream).write(aryEq(bytes("x<head>")));
        assertTrue(first.hasInjected());
    }

    @Test
    public void write_withConcurrentWrappersSharingFlag_exactlyOneInjects() throws Exception {
        int threads = 8;
        AtomicBoolean sharedFlag = new AtomicBoolean(false);
        byte[] data = bytes("x<head>y");
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final NewRelicOutputStreamWrapper wrapper = new NewRelicOutputStreamWrapper(mockStream, sharedFlag);
                futures.add(executor.submit(new Callable<Void>() {
                    @Override
                    public Void call() throws IOException, InterruptedException {
                        ready.countDown();
                        start.await();
                        wrapper.write(data);
                        return null;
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

        verify(mockStream, times(1)).write(aryEq(bytes("x<head>")));
        verify(mockStream, times(1)).write(aryEq(bytes("y")));
        verify(mockStream, times(threads - 1)).write(aryEq(data), eq(0), eq(data.length));
    }
}
