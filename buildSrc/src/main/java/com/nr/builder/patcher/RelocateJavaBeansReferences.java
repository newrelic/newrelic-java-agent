/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.builder.patcher;

import com.nr.builder.Const;
import com.nr.builder.Patcher;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@code java.beans} lives in the {@code java.desktop} module, which is missing from minimal JREs created with
 * {@code jlink}. A few bundled dependencies reference it, and some of those references are hit while the agent starts
 * (for example, every {@code new Yaml()} and the Log4j {@code LoggerContext}).
 * <p>
 * This patcher points those references at the stand-in classes in {@code com.newrelic.agent.deps.java.beans}
 * so the dependencies link without {@code java.desktop}. It only touches classes from our dependencies, so
 * instrumented applications keep using the real {@code java.beans}.
 */
public class RelocateJavaBeansReferences implements Patcher {
    private static final String JAVA_BEANS_PACKAGE = "java/beans/";
    private static final String STAND_IN_PACKAGE = "com/newrelic/agent/deps/java/beans/";

    @Override
    public ClassVisitor getVerificationVisitor(ClassVisitor next, AtomicBoolean shouldTransform) {
        // ClassRemapper skips method bodies when it has no delegate, which would hide references from this check.
        ClassVisitor visitMethodBodies = new ClassVisitor(Const.ASM_API, next) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, name, descriptor, signature, exceptions);
                return delegate != null ? delegate : new MethodVisitor(api) {
                };
            }
        };
        return new ClassRemapper(visitMethodBodies, new JavaBeansRemapper(shouldTransform));
    }

    @Override
    public ClassVisitor getRewritingVisitor(ClassVisitor next) {
        return new ClassRemapper(next, new JavaBeansRemapper(new AtomicBoolean()));
    }

    private static class JavaBeansRemapper extends Remapper {
        private final AtomicBoolean javaBeansReferenced;

        JavaBeansRemapper(AtomicBoolean javaBeansReferenced) {
            this.javaBeansReferenced = javaBeansReferenced;
        }

        @Override
        public String map(String internalName) {
            if (internalName.startsWith(JAVA_BEANS_PACKAGE)) {
                javaBeansReferenced.set(true);
                return STAND_IN_PACKAGE + internalName.substring(JAVA_BEANS_PACKAGE.length());
            }
            return internalName;
        }
    }
}
