/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.builder.patcher;

import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RelocateJavaBeansReferencesTest {
    private static final String STAND_IN_PACKAGE = "com/newrelic/agent/deps/java/beans/";

    private final RelocateJavaBeansReferences patcher = new RelocateJavaBeansReferences();

    @Test
    public void verification_flagsReferenceInMethodBody_whenNoDelegateVisitor() {
        AtomicBoolean shouldTransform = new AtomicBoolean();

        new ClassReader(classReferencingJavaBeans()).accept(patcher.getVerificationVisitor(null, shouldTransform), 0);

        assertTrue(shouldTransform.get());
    }

    @Test
    public void verification_flagsFieldDescriptorOnlyReference() {
        AtomicBoolean shouldTransform = new AtomicBoolean();
        ClassWriter writer = newClass("Sample");
        writer.visitField(Opcodes.ACC_PRIVATE, "listener", "Ljava/beans/PropertyChangeListener;", null, null).visitEnd();
        writer.visitEnd();

        new ClassReader(writer.toByteArray()).accept(patcher.getVerificationVisitor(null, shouldTransform), 0);

        assertTrue(shouldTransform.get());
    }

    @Test
    public void verification_ignoresClassWithoutJavaBeansReference() {
        AtomicBoolean shouldTransform = new AtomicBoolean();

        new ClassReader(classWithoutJavaBeans()).accept(patcher.getVerificationVisitor(null, shouldTransform), 0);

        assertFalse(shouldTransform.get());
    }

    @Test
    public void rewriting_pointsEveryReferenceAtStandIns() {
        ClassWriter writer = new ClassWriter(0);
        new ClassReader(classReferencingJavaBeans()).accept(patcher.getRewritingVisitor(writer), 0);

        Set<String> referenced = referencedTypes(writer.toByteArray());

        for (String type : referenced) {
            assertFalse("Still references " + type, type.startsWith("java/beans/"));
        }
        assertTrue(referenced.contains(STAND_IN_PACKAGE + "PropertyChangeEvent"));
        assertTrue(referenced.contains(STAND_IN_PACKAGE + "PropertyChangeListener"));
        assertTrue(referenced.contains(STAND_IN_PACKAGE + "IntrospectionException"));
    }

    @Test
    public void rewriting_leavesUnrelatedClassUnchanged() {
        byte[] original = classWithoutJavaBeans();
        ClassWriter writer = new ClassWriter(0);

        new ClassReader(original).accept(patcher.getRewritingVisitor(writer), 0);

        assertEquals(referencedTypes(original), referencedTypes(writer.toByteArray()));
    }

    /**
     * References java.beans from a field, a method descriptor, a method body and an exception handler.
     */
    private static byte[] classReferencingJavaBeans() {
        ClassWriter writer = newClass("Sample");
        writer.visitField(Opcodes.ACC_PRIVATE, "listener", "Ljava/beans/PropertyChangeListener;", null, null).visitEnd();

        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, "fire", "(Ljava/lang/Object;)V", null, null);
        method.visitCode();
        Label start = new Label();
        Label end = new Label();
        Label handler = new Label();
        method.visitTryCatchBlock(start, end, handler, "java/beans/IntrospectionException");
        method.visitLabel(start);
        method.visitTypeInsn(Opcodes.NEW, "java/beans/PropertyChangeEvent");
        method.visitInsn(Opcodes.POP);
        method.visitLabel(end);
        method.visitInsn(Opcodes.RETURN);
        method.visitLabel(handler);
        method.visitInsn(Opcodes.POP);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(1, 2);
        method.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] classWithoutJavaBeans() {
        ClassWriter writer = newClass("Plain");
        writer.visitField(Opcodes.ACC_PRIVATE, "name", "Ljava/lang/String;", null, null).visitEnd();
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, "run", "()V", null, null);
        method.visitCode();
        method.visitTypeInsn(Opcodes.NEW, "java/util/ArrayList");
        method.visitInsn(Opcodes.POP);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(1, 1);
        method.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static ClassWriter newClass(String name) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "com/newrelic/agent/deps/test/" + name, null, "java/lang/Object", null);
        return writer;
    }

    /**
     * Every type name ASM resolves while reading the class: fields, descriptors, instructions and exception handlers.
     */
    private static Set<String> referencedTypes(byte[] classBytes) {
        Set<String> types = new HashSet<>();
        new ClassReader(classBytes).accept(new ClassRemapper(new ClassWriter(0), new Remapper() {
            @Override
            public String map(String internalName) {
                types.add(internalName);
                return internalName;
            }
        }), 0);
        return types;
    }
}
