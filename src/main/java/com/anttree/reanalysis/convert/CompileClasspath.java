package com.anttree.reanalysis.convert;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.reverse.MemberAliases;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * 패치 컴파일에 사용할 클래스패스. dex2jar 결과를 jadx 디컴파일 코드와 같은 모양으로 맞춘 사본을 만든다.
 * <ul>
 *   <li>기본 패키지 클래스는 jadx 표기와 같이 defpackage로 옮긴다.</li>
 *   <li>Java 식별자가 아닌 멤버 이름은 jadx 별칭으로 바꾼다.</li>
 *   <li>synthetic 표시를 지워 Kotlin의 $default 메서드처럼 jadx 코드에 나타나는 멤버를 javac가 찾을 수 있게 한다.</li>
 *   <li>패치 대상 클래스는 private/final을 푼 사본을 맨 앞에 두어, 패치 클래스가 대상 클래스를 상속하고
 *       private 멤버를 바로 참조할 수 있게 한다.</li>
 * </ul>
 * 컴파일에만 쓰며, 병합할 때 이름을 원래대로 되돌리므로 결과물에는 영향이 없다.
 */
public final class CompileClasspath {

    private static final String VIEW_DIRECTORY = "view-v1";

    private CompileClasspath() {
    }

    /**
     * @param patchTargets 패치 대상 클래스의 JVM 내부 이름
     */
    public static List<Path> of(
            ClassJars jars,
            Path workDirectory,
            MemberAliases aliases,
            Set<String> patchTargets
    ) {
        boolean relocation = hasDefaultPackageClasses(jars.jarPaths());
        CompileView view = new CompileView(relocation, aliases);
        List<Path> base = new ArrayList<>();
        for (Path jar : jars.jarPaths()) {
            base.add(view.write(jar, workDirectory.resolve(VIEW_DIRECTORY).resolve(jar.getFileName())));
        }
        if (patchTargets.isEmpty()) {
            return base;
        }
        Set<String> targetNames = patchTargets.stream()
                .map(name -> relocation ? DefaultPackage.relocate(name) : name)
                .collect(Collectors.toSet());
        List<Path> classpath = new ArrayList<>();
        classpath.add(new TargetAccessWidener(targetNames).write(base, workDirectory.resolve("patch-targets-open.jar")));
        classpath.addAll(base);
        return classpath;
    }

    private static boolean hasDefaultPackageClasses(List<Path> jars) {
        for (Path jar : jars) {
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (name.endsWith(".class") && name.indexOf('/') < 0) {
                        return true;
                    }
                }
            } catch (IOException e) {
                throw new ReAnalysisException(Messages.get("compileclasspath.jar.read.failed", jar), e);
            }
        }
        return false;
    }

    private static final class CompileView {

        private final boolean relocation;
        private final Remapper remapper;

        private CompileView(boolean relocation, MemberAliases aliases) {
            this.relocation = relocation;
            this.remapper = new ViewRemapper(relocation, aliases);
        }

        private Path write(Path source, Path target) {
            try {
                if (Files.exists(target) && Files.getLastModifiedTime(target).compareTo(Files.getLastModifiedTime(source)) >= 0) {
                    return target;
                }
                Files.createDirectories(target.getParent());
                try (ZipFile input = new ZipFile(source.toFile());
                     OutputStream file = Files.newOutputStream(target);
                     ZipOutputStream output = new ZipOutputStream(file)) {
                    Enumeration<? extends ZipEntry> entries = input.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry entry = entries.nextElement();
                        if (!entry.isDirectory() && entry.getName().endsWith(".class")) {
                            writeClass(input, entry, output);
                        }
                    }
                }
                AppLog.info(Messages.get("compileclasspath.created", target.getFileName()));
                return target;
            } catch (IOException e) {
                throw new ReAnalysisException(Messages.get("compileclasspath.jar.create.failed", source), e);
            }
        }

        private void writeClass(ZipFile input, ZipEntry entry, ZipOutputStream output) throws IOException {
            byte[] bytes;
            try (InputStream stream = input.getInputStream(entry)) {
                bytes = stream.readAllBytes();
            }
            ClassWriter writer = new ClassWriter(0);
            new ClassReader(bytes).accept(new SyntheticRemoval(new ClassRemapper(writer, remapper)), ClassReader.SKIP_CODE);
            String name = entry.getName();
            String className = name.substring(0, name.length() - ".class".length());
            String viewName = relocation ? DefaultPackage.relocate(className) : className;
            output.putNextEntry(new ZipEntry(viewName + ".class"));
            output.write(writer.toByteArray());
            output.closeEntry();
        }
    }

    private static final class ViewRemapper extends Remapper {

        private final boolean relocation;
        private final MemberAliases aliases;

        private ViewRemapper(boolean relocation, MemberAliases aliases) {
            this.relocation = relocation;
            this.aliases = aliases;
        }

        @Override
        public String map(String internalName) {
            if (!relocation || internalName.startsWith("[") || !DefaultPackage.isDefaultPackageClass(internalName)) {
                return null;
            }
            return DefaultPackage.relocate(internalName);
        }

        @Override
        public String mapMethodName(String owner, String name, String descriptor) {
            return aliases.aliasOf(owner, name, descriptor).orElse(name);
        }

        @Override
        public String mapFieldName(String owner, String name, String descriptor) {
            return aliases.aliasOf(owner, name, ":" + descriptor).orElse(name);
        }
    }

    /**
     * 브리지 메서드를 제외한 멤버의 synthetic 표시를 지운다. 브리지 메서드까지 보이면 오버로드가 모호해진다.
     */
    private static final class SyntheticRemoval extends ClassVisitor {

        private SyntheticRemoval(ClassVisitor next) {
            super(Opcodes.ASM9, next);
        }

        @Override
        public FieldVisitor visitField(
                int access,
                String name,
                String descriptor,
                String signature,
                Object value
        ) {
            return super.visitField(access & ~Opcodes.ACC_SYNTHETIC, name, descriptor, signature, value);
        }

        @Override
        public MethodVisitor visitMethod(
                int access,
                String name,
                String descriptor,
                String signature,
                String[] exceptions
        ) {
            boolean bridge = (access & Opcodes.ACC_BRIDGE) != 0;
            int visible = bridge ? access : access & ~Opcodes.ACC_SYNTHETIC;
            return super.visitMethod(visible, name, descriptor, signature, exceptions);
        }
    }
}
