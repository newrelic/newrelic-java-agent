/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.tls;

import com.newrelic.weave.utils.ClassCache;
import com.newrelic.weave.utils.ClassInformation;
import com.newrelic.weave.utils.ClassLoaderFinder;
import com.newrelic.weave.utils.WeaveUtils;
import com.newrelic.weave.weavepackage.PackageValidationResult;
import com.newrelic.weave.weavepackage.PackageWeaveResult;
import com.newrelic.weave.weavepackage.WeavePackage;
import com.newrelic.weave.weavepackage.WeavePackageConfig;

import com.newrelic.agent.deps.org.objectweb.asm.commons.Method;

import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Weaves the named test classes with the real {@code X509ExtendedTrustManager_Instrumentation} using the weaver
 * directly, then defines the result. The instrumentation test runner cannot do this: the weave targets a bootstrap
 * class, and the runner has no Instrumentation instance, so its weave package manager marks the package invalid and
 * weaves nothing. Classes not named here, such as TlsEvents, load from the parent.
 */
final class WeavedClassLoader extends ClassLoader {

    private static final String WEAVE_CLASS = "javax.net.ssl.X509ExtendedTrustManager_Instrumentation";

    private final Map<String, byte[]> weaved = new HashMap<>();

    WeavedClassLoader(Set<String> classNames) throws Exception {
        super(WeavedClassLoader.class.getClassLoader());
        ClassLoader parent = getParent();
        ClassCache cache = new ClassCache(new ClassLoaderFinder(parent));

        byte[] weaveBytes = bytesOf(WEAVE_CLASS, parent);
        assertNotNull("weave class is missing", weaveBytes);
        WeavePackageConfig config = WeavePackageConfig.builder().name("tls-test").source("tls-test").build();
        PackageValidationResult validation = new WeavePackage(config, Collections.singletonList(weaveBytes)).validate(cache);
        assertTrue("weave is invalid: " + validation.getViolations(), validation.succeeded());

        for (String className : classNames) {
            String internalName = WeaveUtils.getClassInternalName(className);
            ClassInformation information = cache.getClassInformation(internalName);
            PackageWeaveResult result = validation.weave(internalName,
                    information.getAllSuperNames(cache).toArray(new String[0]),
                    information.getAllInterfaces(cache).toArray(new String[0]),
                    bytesOf(className, parent), cache, Collections.<Method, Collection<String>>emptyMap());
            assertTrue(className + " was not woven", result.weavedClass());
            weaved.put(className, result.getCompositeBytes(cache));
        }
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        byte[] bytes = weaved.get(name);
        if (bytes == null) {
            return super.loadClass(name, resolve);
        }
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            return loaded != null ? loaded : defineClass(name, bytes, 0, bytes.length);
        }
    }

    private static byte[] bytesOf(String className, ClassLoader loader) throws IOException {
        return WeaveUtils.getClassBytesFromClassLoaderResource(className, loader);
    }
}
