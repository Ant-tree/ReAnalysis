package com.anttree.reanalysis.convert;

import com.anttree.reanalysis.common.FileOperations;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * 패치 대상 클래스(와 그 내부 클래스)의 private, final을 해제한 사본을 컴파일용 jar로 만든다.
 * Kotlin 파일 클래스(MainActivityKt 등)처럼 생성자가 없는 클래스에는 인자 없는 생성자를 넣어,
 * 대상 클래스를 상속하는 패치 클래스가 컴파일되게 한다. 패치 클래스의 생성자는 병합되지 않는다.
 */
final class TargetAccessWidener {

    private static final int CLOSED = Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL;

    private final Set<String> targets;

    TargetAccessWidener(Set<String> targets) {
        this.targets = Set.copyOf(targets);
    }

    Path write(List<Path> classpath, Path output) {
        FileOperations.createDirectories(output.getParent());
        try (OutputStream file = Files.newOutputStream(output);
             ZipOutputStream jar = new ZipOutputStream(file)) {
            for (Path source : classpath) {
                copyTargets(source, jar);
            }
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("targetaccesswidener.failed"), e);
        }
        return output;
    }

    private void copyTargets(Path source, ZipOutputStream jar) throws IOException {
        try (ZipFile zip = new ZipFile(source.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.endsWith(".class") || !isTargetOrNested(name.substring(0, name.length() - ".class".length()))) {
                    continue;
                }
                byte[] bytes;
                try (InputStream input = zip.getInputStream(entry)) {
                    bytes = input.readAllBytes();
                }
                jar.putNextEntry(new ZipEntry(name));
                jar.write(widen(bytes));
                jar.closeEntry();
            }
        }
    }

    private boolean isTargetOrNested(String className) {
        for (String target : targets) {
            if (className.equals(target) || className.startsWith(target + "$")) {
                return true;
            }
        }
        return false;
    }

    private byte[] widen(byte[] bytes) {
        ClassWriter writer = new ClassWriter(0);
        new ClassReader(bytes).accept(new Widening(writer), 0);
        return writer.toByteArray();
    }

    private final class Widening extends ClassVisitor {

        private boolean hasConstructor;
        private boolean isInterface;

        private Widening(ClassVisitor next) {
            super(Opcodes.ASM9, next);
        }

        @Override
        public void visitEnd() {
            if (!hasConstructor && !isInterface) {
                MethodVisitor constructor = super.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
                constructor.visitEnd();
            }
            super.visitEnd();
        }

        @Override
        public void visit(
                int version,
                int access,
                String name,
                String signature,
                String superName,
                String[] interfaces
        ) {
            isInterface = (access & Opcodes.ACC_INTERFACE) != 0;
            super.visit(version, access & ~CLOSED, name, signature, superName, interfaces);
        }

        @Override
        public void visitInnerClass(
                String name,
                String outerName,
                String innerName,
                int access
        ) {
            int widened = isTargetOrNested(name) ? access & ~CLOSED : access;
            super.visitInnerClass(name, outerName, innerName, widened);
        }

        @Override
        public FieldVisitor visitField(
                int access,
                String name,
                String descriptor,
                String signature,
                Object value
        ) {
            return super.visitField(access & ~CLOSED, name, descriptor, signature, value);
        }

        @Override
        public MethodVisitor visitMethod(
                int access,
                String name,
                String descriptor,
                String signature,
                String[] exceptions
        ) {
            hasConstructor |= "<init>".equals(name);
            return super.visitMethod(access & ~CLOSED, name, descriptor, signature, exceptions);
        }
    }
}
