/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.NoOpPrivateApi;
import com.newrelic.agent.bridge.PrivateApi;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.lang.ref.WeakReference;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "leave-me-alone" })
public class TlsFlushHookTest {

    /**
     * The first event is recorded on an application thread whose context class loader is a throwaway loader and whose
     * stack holds a class that loader defined. The shutdown hook must not keep that loader reachable. A thread keeps
     * its creator's context class loader and access control context, and the access control context holds the
     * protection domains, and so the loaders, of the creator's stack frames. JDK 8, 11 and 17 retain it; JDK 25 does not.
     */
    @Test
    public void shutdownHookDoesNotHoldTheApplicationClassLoader() throws Exception {
        final AtomicReference<Runnable> sampler = new AtomicReference<>();
        PrivateApi previousApi = AgentBridge.privateApi;
        boolean previouslyScheduled = TlsEvents.flushScheduled.getAndSet(false);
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
        TlsEvents.FlushSampler flushSampler = null;
        try {
            WeakReference<ClassLoader> applicationLoader = scheduleFlushOnApplicationThread();
            assertNotNull("the flush sampler was not registered", sampler.get());

            // The agent's sampler thread runs the sampler, and its first run registers the hook.
            Thread agentThread = new Thread(sampler.get(), "test-agent-sampler");
            agentThread.start();
            agentThread.join();
            flushSampler = (TlsEvents.FlushSampler) sampler.get();
            Thread hook = flushSampler.hook;
            assertNotNull("the shutdown hook was not registered", hook);
            assertNull(hook.getContextClassLoader());
            assertTrue(hook.isDaemon());

            // The hook stays registered and reachable, as it is in a real JVM. The loader must still be collectable.
            for (int attempt = 0; attempt < 40 && applicationLoader.get() != null; attempt++) {
                System.gc();
                Thread.sleep(50);
            }
            assertNull("the shutdown hook thread keeps the application class loader reachable", applicationLoader.get());
            assertEquals(Thread.State.NEW, hook.getState());
            Runtime.getRuntime().removeShutdownHook(hook);
        } finally {
            AgentBridge.privateApi = previousApi;
            TlsEvents.flushScheduled.set(previouslyScheduled);
        }
    }

    // A separate method so that nothing here keeps the loader reachable when it returns.
    private static WeakReference<ClassLoader> scheduleFlushOnApplicationThread() throws Exception {
        DefiningLoader loader = new DefiningLoader();
        Class<?> frameClass = loader.define(ApplicationFrame.class);
        Runnable schedule = new Runnable() {
            @Override
            public void run() {
                TlsEvents.scheduleFlush();
            }
        };
        Runnable frame = (Runnable) frameClass.getConstructor(Runnable.class).newInstance(schedule);
        Thread application = new Thread(frame, "test-application");
        application.setContextClassLoader(loader);
        application.start();
        application.join();
        return new WeakReference<ClassLoader>(loader);
    }

    /** Public and loaded by the throwaway loader, so its protection domain is on the application thread's stack. */
    public static final class ApplicationFrame implements Runnable {
        private final Runnable target;

        public ApplicationFrame(Runnable target) {
            this.target = target;
        }

        @Override
        public void run() {
            target.run();
        }
    }

    private static final class DefiningLoader extends URLClassLoader {
        DefiningLoader() {
            super(new URL[0], TlsFlushHookTest.class.getClassLoader());
        }

        Class<?> define(Class<?> source) throws Exception {
            String resource = source.getName().replace('.', '/') + ".class";
            try (InputStream in = source.getClassLoader().getResourceAsStream(resource)) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                for (int read; (read = in.read(buffer)) > 0; ) {
                    bytes.write(buffer, 0, read);
                }
                return defineClass(source.getName(), bytes.toByteArray(), 0, bytes.size());
            }
        }
    }
}
