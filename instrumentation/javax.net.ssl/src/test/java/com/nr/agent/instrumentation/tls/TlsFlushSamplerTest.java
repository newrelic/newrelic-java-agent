/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import com.newrelic.agent.bridge.Agent;
import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.NoOpPrivateApi;
import com.newrelic.agent.bridge.PrivateApi;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.api.agent.Logger;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.Closeable;
import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

import static org.junit.Assert.assertEquals;

/**
 * The agent's sampler service logs anything thrown from a sampler at ERROR on every run.
 */
@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "leave-me-alone" })
public class TlsFlushSamplerTest {

    private static TestCertificates.Issued rsaRoot;
    private static TestCertificates.Issued rsaLeaf;
    private static TlsTestSupport.Server rsaServer;

    private PrivateApi previousApi;
    private boolean previouslyScheduled;

    @BeforeClass
    public static void startServer() throws Exception {
        rsaRoot = TestCertificates.rsaRoot();
        rsaLeaf = TestCertificates.rsaLeaf(rsaRoot);
        rsaServer = new TlsTestSupport.Server(rsaLeaf, rsaLeaf.certificate, rsaRoot.certificate);
    }

    @AfterClass
    public static void stopServer() throws Exception {
        rsaServer.close();
    }

    @Before
    public void swapApi() {
        TlsTestSupport.reset();
        previousApi = AgentBridge.privateApi;
        previouslyScheduled = TlsEvents.flushScheduled.getAndSet(false);
    }

    @After
    public void restoreApi() {
        AgentBridge.privateApi = previousApi;
        TlsEvents.flushScheduled.set(previouslyScheduled);
        TlsTestSupport.reset();
    }

    @Test
    public void aThrowFromTheSamplerDoesNotReachTheSamplerService() throws Exception {
        final AtomicReference<Runnable> sampler = new AtomicReference<>();
        AgentBridge.privateApi = new NoOpPrivateApi() {
            @Override
            public Closeable addSampler(Runnable runnable, int period, TimeUnit unit) {
                sampler.set(runnable);
                return new Closeable() {
                    @Override
                    public void close() throws IOException {
                    }
                };
            }
        };
        handshake("only.example");
        final TlsEvents.FlushSampler flushSampler = (TlsEvents.FlushSampler) sampler.get();

        final List<Level> logged = new ArrayList<>();
        final Agent realAgent = AgentBridge.agent;
        final Logger recordingLogger = (Logger) Proxy.newProxyInstance(Logger.class.getClassLoader(), new Class<?>[] { Logger.class },
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        if (args != null && args.length > 0 && args[0] instanceof Level) {
                            logged.add((Level) args[0]);
                        }
                        return null;
                    }
                });
        AgentBridge.agent = (Agent) Proxy.newProxyInstance(Agent.class.getClassLoader(), new Class<?>[] { Agent.class },
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                        if (method.getName().equals("getLinkingMetadata")) {
                            throw new IllegalStateException("linking metadata");
                        }
                        if (method.getName().equals("getLogger")) {
                            return recordingLogger;
                        }
                        try {
                            return method.invoke(realAgent, args);
                        } catch (InvocationTargetException e) {
                            throw e.getCause();
                        }
                    }
                });
        TlsEvents.errorLogged.set(false);
        try {
            flushSampler.run();
            handshakeAfterReset("second.example");
            flushSampler.run();
            assertEquals("a failure is logged once, at FINE", Collections.singletonList(Level.FINE), logged);
        } finally {
            AgentBridge.agent = realAgent;
            TlsEvents.errorLogged.set(false);
            if (flushSampler.hook != null) {
                Runtime.getRuntime().removeShutdownHook(flushSampler.hook);
            }
        }
    }

    @Test
    public void aFailingLoggerDoesNotLetASamplerThrowEscape() throws Exception {
        final AtomicReference<Runnable> sampler = new AtomicReference<>();
        AgentBridge.privateApi = new NoOpPrivateApi() {
            @Override
            public Closeable addSampler(Runnable runnable, int period, TimeUnit unit) {
                sampler.set(runnable);
                return new Closeable() {
                    @Override
                    public void close() throws IOException {
                    }
                };
            }
        };
        handshake("only.example");
        final TlsEvents.FlushSampler flushSampler = (TlsEvents.FlushSampler) sampler.get();

        final Agent realAgent = AgentBridge.agent;
        AgentBridge.agent = (Agent) Proxy.newProxyInstance(Agent.class.getClassLoader(), new Class<?>[] { Agent.class },
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                        if (method.getName().equals("getLinkingMetadata") || method.getName().equals("getLogger")) {
                            throw new IllegalStateException(method.getName());
                        }
                        try {
                            return method.invoke(realAgent, args);
                        } catch (InvocationTargetException e) {
                            throw e.getCause();
                        }
                    }
                });
        TlsEvents.errorLogged.set(false);
        try {
            flushSampler.run();
        } finally {
            AgentBridge.agent = realAgent;
            TlsEvents.errorLogged.set(false);
            if (flushSampler.hook != null) {
                Runtime.getRuntime().removeShutdownHook(flushSampler.hook);
            }
        }
    }

    private static void handshakeAfterReset(String serverName) throws Exception {
        TlsEvents.window.set(new TlsEvents.Window(System.currentTimeMillis()));
        handshake(serverName);
    }

    private static void handshake(String serverName) throws Exception {
        TlsTestSupport.handshake(rsaServer.port(), "TLSv1.3", new TlsTestSupport.ChainTrustManager(rsaRoot.certificate), serverName);
    }
}
