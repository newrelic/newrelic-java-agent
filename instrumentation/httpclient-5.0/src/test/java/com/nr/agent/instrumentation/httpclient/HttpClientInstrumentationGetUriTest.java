/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.httpclient;

import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.HttpRequest;
import org.junit.Test;

import java.lang.reflect.Method;
import java.net.URI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Deliberately does not use the InstrumentationTestRunner: its classloader hides weave classes, which would make the
 * private getUri method of HttpClient_Instrumentation unreachable.
 */
public class HttpClientInstrumentationGetUriTest {

    @Test
    public void getUriWithTargetExcludesQueryString() throws Exception {
        HttpHost target = new HttpHost("http", "localhost", 8080);
        HttpGet httpGet = new HttpGet("/path/resource?token=abc&user=bob");

        URI uri = invokeGetUri(target, httpGet);

        assertEquals("http://localhost:8080/path/resource", uri.toString());
        assertNull(uri.getRawQuery());
    }

    @Test
    public void getUriWithoutTargetExcludesQueryString() throws Exception {
        HttpGet httpGet = new HttpGet("http://localhost:8080/path/resource?token=abc&user=bob");

        URI uri = invokeGetUri(null, httpGet);

        assertEquals("http://localhost:8080/path/resource", uri.toString());
        assertNull(uri.getRawQuery());
    }

    @Test
    public void getUriWithoutQueryStringIsUnchanged() throws Exception {
        HttpHost target = new HttpHost("http", "localhost", 8080);
        HttpGet httpGet = new HttpGet("/path/resource");

        URI uri = invokeGetUri(target, httpGet);

        assertEquals("http://localhost:8080/path/resource", uri.toString());
    }

    // getUri is a private static method, so reflection is the only way to reach it from a test
    private URI invokeGetUri(HttpHost target, HttpRequest request) throws Exception {
        Class<?> instrumentationClass = Class.forName("org.apache.hc.client5.http.classic.HttpClient_Instrumentation");
        Method getUri = instrumentationClass.getDeclaredMethod("getUri", HttpHost.class, HttpRequest.class);
        getUri.setAccessible(true);
        return (URI) getUri.invoke(null, target, request);
    }
}
