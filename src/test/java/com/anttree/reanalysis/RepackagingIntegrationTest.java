package com.anttree.reanalysis;

import com.anttree.reanalysis.build.BuildOutput;
import com.anttree.reanalysis.build.PackageRebuilder;
import com.anttree.reanalysis.common.ProgressSink;
import com.anttree.reanalysis.convert.ClassPathReader;
import com.anttree.reanalysis.patch.PatchTemplate;
import com.anttree.reanalysis.patch.PatchTemplateGenerator;
import com.anttree.reanalysis.patch.compile.CompilationResult;
import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.reverse.MemberEntry;
import com.anttree.reanalysis.session.AnalysisSession;
import com.anttree.reanalysis.settings.AndroidSdk;
import com.anttree.reanalysis.settings.AppHome;
import com.anttree.reanalysis.settings.AppSettings;
import com.anttree.reanalysis.sign.KeystoreGenerator;
import com.anttree.reanalysis.sign.SigningCredentials;
import com.anttree.reanalysis.sign.SigningKey;
import com.android.apksig.ApkVerifier;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.Opcodes;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Enumeration;
import java.util.List;
import java.util.Optional;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 실제 APK/AAB로 열기 -> 패치 작성 -> 컴파일 -> 병합 -> dex 재생성 -> 서명까지 확인한다.
 * -Dreanalysis.sampleApk=경로, -Dreanalysis.sampleAab=경로 로 입력 파일을 지정하지 않으면 건너뛴다.
 */
class RepackagingIntegrationTest {

    private static final String MARKER = "REANALYSIS_MARKER";
    private static final char[] PASSWORD = "reanalysis-test".toCharArray();

    @TempDir
    Path temp;

    @Test
    void patchesApkAndSigns() throws Exception {
        Path sample = sample("reanalysis.sampleApk");
        BuildOutput output = patchAndBuild(sample, new AppSettings());
        ApkVerifier.Result verification = new ApkVerifier.Builder(output.packagePath().toFile()).build().verify();
        assertTrue(verification.isVerified(), "APK 서명 검증 실패: " + verification.getErrors());
        assertMarkerPresent(output.packagePath());
    }

    @Test
    void patchesApkWithFullRoundTrip() throws Exception {
        Path sample = sample("reanalysis.sampleApk");
        AppSettings settings = new AppSettings();
        settings.changeFullDexRoundTrip(true);
        BuildOutput output = patchAndBuild(sample, settings);
        assertTrue(new ApkVerifier.Builder(output.packagePath().toFile()).build().verify().isVerified());
        assertMarkerPresent(output.packagePath());
    }

    /**
     * Kotlin 파일 클래스(MainActivityKt 등)처럼 생성자가 없는 클래스도 상속 방식 패치로 컴파일되어야 한다.
     */
    @Test
    void patchesClassWithoutConstructor() throws Exception {
        Path sample = sample("reanalysis.sampleApk");
        AppHome home = new AppHome(temp.resolve("home"));
        AndroidSdk sdk = new AndroidSdk(AndroidSdk.detectDefaultLocation().map(Path::toString).orElse(null), home);
        try (AnalysisSession session = AnalysisSession.open(sample, home.defaultWorkspaceRoot(), ProgressSink.NONE);
             ClassPathReader platform = new ClassPathReader(List.of(sdk.androidJar()))) {
            String packagePrefix = session.manifest().packageName() + ".";
            ClassEntry target = session.decompiler().catalog().all().stream()
                    .filter(entry -> entry.rawName().startsWith(packagePrefix) && !entry.isInner() && !entry.isInterface())
                    .filter(entry -> entry.members().stream().noneMatch(member -> "<init>".equals(member.name())))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("생성자 없는 클래스가 없습니다."));
            System.out.println("생성자 없는 패치 대상: " + target.rawName());
            PatchTemplateGenerator generator = new PatchTemplateGenerator(session.decompiler(), platform);
            assertTrue(generator.canExtend(target));
            String className = PatchTemplateGenerator.patchClassNameFor(target, session.patches()::contains);
            PatchTemplate template = generator.createPatch(className, target, List.of());
            String source = insertBeforeLastBrace(template.text(), "    @Add\n"
                    + "    public static String reanalysisMarker() {\n"
                    + "        return \"" + MARKER + "_LAMBDA\";\n"
                    + "    }\n");
            session.patches().create(template.className(), source);

            BuildOutput output = new PackageRebuilder(session, sdk, new AppSettings()).build(Optional.of(createSigningKey()), ProgressSink.NONE);
            assertTrue(new ApkVerifier.Builder(output.packagePath().toFile()).build().verify().isVerified());
            patchedClass = target.internalName();
            assertMarkerPresent(output.packagePath());
        }
    }

    /**
     * Kotlin 람다 클래스(ComposableSingletons$MainActivityKt$lambda-4$1)처럼 이름에 '-'가 들어간 클래스도 패치할 수 있어야 한다.
     */
    @Test
    void patchesClassWithInvalidJavaName() throws Exception {
        Path sample = sample("reanalysis.sampleApk");
        AppHome home = new AppHome(temp.resolve("home"));
        AndroidSdk sdk = new AndroidSdk(AndroidSdk.detectDefaultLocation().map(Path::toString).orElse(null), home);
        try (AnalysisSession session = AnalysisSession.open(sample, home.defaultWorkspaceRoot(), ProgressSink.NONE);
             ClassPathReader platform = new ClassPathReader(List.of(sdk.androidJar()))) {
            String packagePrefix = session.manifest().packageName() + ".";
            ClassEntry target = session.decompiler().catalog().all().stream()
                    .filter(entry -> entry.rawName().startsWith(packagePrefix) && entry.simpleName().contains("-"))
                    .filter(entry -> entry.members().stream().anyMatch(member -> member.isMethod() && member.name().equals("invoke") && member.descriptor().endsWith(")V")))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("이름에 '-'가 있는 클래스가 없습니다."));
            MemberEntry invoke = target.members().stream()
                    .filter(member -> member.isMethod() && member.name().equals("invoke") && member.descriptor().endsWith(")V"))
                    .findFirst()
                    .orElseThrow();
            PatchTemplateGenerator generator = new PatchTemplateGenerator(session.decompiler(), platform);
            String className = PatchTemplateGenerator.patchClassNameFor(target, session.patches()::contains);
            System.out.println("이름이 특이한 패치 대상: " + target.rawName() + " -> " + className + " (상속 " + generator.canExtend(target) + ")");
            PatchTemplate template = generator.createPatch(className, target, List.of(invoke));
            String source = callMarkerFromReplacedMethod(insertBeforeLastBrace(template.text(), markerMembers()));
            session.patches().create(template.className(), source);
            System.out.println(source);

            BuildOutput output = new PackageRebuilder(session, sdk, new AppSettings()).build(Optional.of(createSigningKey()), ProgressSink.NONE);
            assertTrue(new ApkVerifier.Builder(output.packagePath().toFile()).build().verify().isVerified());
            patchedClass = target.internalName();
            assertMarkerPresent(output.packagePath());
        }
    }

    @Test
    void patchesBundleAndSigns() throws Exception {
        Path sample = sample("reanalysis.sampleAab");
        BuildOutput output = patchAndBuild(sample, new AppSettings());
        assertTrue(output.isBundle());
        assertTrue(isJarSigned(output.packagePath()), "AAB v1 서명이 없습니다.");
        assertMarkerPresent(output.packagePath());
    }

    private BuildOutput patchAndBuild(Path sample, AppSettings settings) throws Exception {
        AppHome home = new AppHome(temp.resolve("home"));
        AndroidSdk sdk = new AndroidSdk(AndroidSdk.detectDefaultLocation().map(Path::toString).orElse(null), home);
        try (AnalysisSession session = AnalysisSession.open(sample, home.defaultWorkspaceRoot(), ProgressSink.NONE);
             ClassPathReader platform = new ClassPathReader(List.of(sdk.androidJar()))) {
            ClassEntry target = pickTarget(session);
            patchedClass = target.internalName();
            MemberEntry method = voidMethodOf(target).orElseThrow();
            System.out.println("패치 대상: " + target.rawName() + "." + method.name() + method.descriptor() + " (" + target.dexName() + ")");

            PatchTemplateGenerator generator = new PatchTemplateGenerator(session.decompiler(), platform);
            String className = PatchTemplateGenerator.patchClassNameFor(target, session.patches()::contains);
            PatchTemplate template = generator.createPatch(className, target, List.of(method));
            String source = callMarkerFromReplacedMethod(insertBeforeLastBrace(template.text(), markerMembers()));
            session.patches().create(template.className(), source);
            System.out.println(source);

            PackageRebuilder rebuilder = new PackageRebuilder(session, sdk, settings);
            CompilationResult compilation = rebuilder.compile(ProgressSink.NONE);
            assertTrue(compilation.isSuccess(), "컴파일 실패: " + compilation.diagnostics());

            SigningKey key = createSigningKey();
            BuildOutput output = rebuilder.build(Optional.of(key), ProgressSink.NONE);
            assertMergedCalls(session, target);
            return output;
        }
    }

    /**
     * 디컴파일 본문을 그대로 둔 교체 메서드의 맨 앞에서 마커 메서드를 부르도록 한다.
     */
    private static String callMarkerFromReplacedMethod(String source) {
        int replace = source.indexOf("    @Replace\n");
        int bodyStart = source.indexOf('{', replace);
        return source.substring(0, bodyStart + 1) + "\n        reanalysisMarker();" + source.substring(bodyStart + 1);
    }

    private static String markerMembers() {
        return "    @Add\n"
                + "    private static String reanalysisValue = \"" + MARKER + "_FIELD\";\n\n"
                + "    @Add\n"
                + "    private int reanalysisCounter = 7;\n\n"
                + "    @Add\n"
                + "    private void reanalysisMarker() {\n"
                + "        Runnable task = () -> android.util.Log.d(\"ReAnalysis\", \"" + MARKER + "_LAMBDA \" + reanalysisCounter);\n"
                + "        task.run();\n"
                + "        new Thread(new Runnable() {\n"
                + "            @Override\n"
                + "            public void run() {\n"
                + "                android.util.Log.d(\"ReAnalysis\", \"" + MARKER + "_ANONYMOUS\");\n"
                + "            }\n"
                + "        }).start();\n"
                + "        android.util.Log.d(\"ReAnalysis\", \"" + MARKER + "\" + reanalysisValue);\n"
                + "    }\n";
    }

    private static String parameters(MemberEntry method) {
        org.objectweb.asm.Type[] arguments = org.objectweb.asm.Type.getMethodType(method.descriptor()).getArgumentTypes();
        StringBuilder parameters = new StringBuilder();
        for (int i = 0; i < arguments.length; i++) {
            String typeName = arguments[i].getClassName().replace('$', '.');
            boolean defaultPackage = arguments[i].getSort() == org.objectweb.asm.Type.OBJECT && !typeName.contains(".");
            parameters.append(i == 0 ? "" : ", ").append(defaultPackage ? "defpackage." + typeName : typeName).append(" p").append(i);
        }
        return parameters.toString();
    }

    private ClassEntry pickTarget(AnalysisSession session) {
        String packagePrefix = session.manifest().packageName() + ".";
        List<String> libraries = List.of("android.", "androidx.", "kotlin.", "kotlinx.", "com.google.", "org.intellij.", "org.jetbrains.");
        return session.decompiler().catalog().all().stream()
                .filter(entry -> libraries.stream().noneMatch(entry.rawName()::startsWith))
                .filter(entry -> !entry.isInner() && !entry.isInterface())
                .filter(entry -> !entry.simpleName().equals("R") && !entry.simpleName().equals("BuildConfig"))
                .filter(entry -> voidMethodOf(entry).isPresent())
                .min(java.util.Comparator.comparing((ClassEntry entry) -> entry.rawName().startsWith(packagePrefix) ? 0 : 1)
                        .thenComparing(entry -> entry.simpleName().endsWith("Activity") ? 0 : 1))
                .orElseThrow(() -> new AssertionError("패치할 클래스를 찾지 못했습니다."));
    }

    private static Optional<MemberEntry> voidMethodOf(ClassEntry entry) {
        return entry.members().stream()
                .filter(MemberEntry::isMethod)
                .filter(member -> member.descriptor().endsWith(")V"))
                .filter(member -> org.objectweb.asm.Type.getMethodType(member.descriptor()).getArgumentTypes().length <= 3)
                .filter(member -> !member.isConstructor() && !member.isSynthetic() && !member.isStatic())
                .filter(member -> (member.access() & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) == 0)
                .filter(member -> Character.isJavaIdentifierStart(member.name().charAt(0)))
                .findFirst();
    }

    private SigningKey createSigningKey() {
        Path keystore = temp.resolve("test.p12");
        new KeystoreGenerator().generate(keystore, "test", PASSWORD, "CN=ReAnalysis Test");
        try (SigningCredentials credentials = new SigningCredentials(keystore, "test", PASSWORD, PASSWORD)) {
            return SigningKey.load(credentials);
        }
    }

    private String patchedClass;

    private void assertMarkerPresent(Path output) throws Exception {
        boolean found = false;
        try (JarFile archive = new JarFile(output.toFile())) {
            Enumeration<JarEntry> entries = archive.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.getName().endsWith(".dex")) {
                    try (InputStream input = archive.getInputStream(entry)) {
                        found |= new String(input.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1).contains(MARKER + "_LAMBDA");
                    }
                }
            }
        }
        assertTrue(found, "결과 dex에서 패치 문자열을 찾지 못했습니다.");

        AppHome verifyHome = new AppHome(temp.resolve("verify-" + System.nanoTime()));
        try (AnalysisSession reopened = AnalysisSession.open(output, verifyHome.defaultWorkspaceRoot(), ProgressSink.NONE)) {
            System.out.println("재분석 클래스 수: " + reopened.decompiler().catalog().size());
            reopened.decompiler().catalog().find(patchedClass)
                    .map(entry -> reopened.decompiler().decompile(entry).code())
                    .ifPresent(code -> System.out.println("=== 패치 결과 디컴파일 ===\n" + code));
        }
    }

    private static boolean isJarSigned(Path archivePath) throws Exception {
        try (JarFile archive = new JarFile(archivePath.toFile(), true)) {
            JarEntry dex = archive.getJarEntry("base/dex/classes.dex");
            try (InputStream input = archive.getInputStream(dex)) {
                input.readAllBytes();
            }
            return dex.getCodeSigners() != null && dex.getCodeSigners().length > 0;
        }
    }

    /**
     * 병합된 대상 클래스에서 super 호출이 상위 클래스를 가리키고, jadx 별칭 이름이 남아 있지 않은지 확인한다.
     */
    private static void assertMergedCalls(AnalysisSession session, ClassEntry target) throws Exception {
        Path patchedJar = session.workspace().buildDirectory().resolve("dex").resolve(target.dexName()).resolve("patched.jar");
        if (!Files.exists(patchedJar)) {
            patchedJar = session.workspace().buildDirectory().resolve("dex").resolve(target.dexName()).resolve("full.jar");
        }
        try (JarFile jar = new JarFile(patchedJar.toFile())) {
            byte[] bytes = jar.getInputStream(jar.getJarEntry(target.internalName() + ".class")).readAllBytes();
            org.objectweb.asm.tree.ClassNode node = new org.objectweb.asm.tree.ClassNode();
            new org.objectweb.asm.ClassReader(bytes).accept(node, 0);
            for (org.objectweb.asm.tree.MethodNode method : node.methods) {
                for (org.objectweb.asm.tree.AbstractInsnNode insn : method.instructions) {
                    if (!(insn instanceof org.objectweb.asm.tree.MethodInsnNode)) {
                        continue;
                    }
                    org.objectweb.asm.tree.MethodInsnNode call = (org.objectweb.asm.tree.MethodInsnNode) insn;
                    boolean selfSpecial = call.getOpcode() == Opcodes.INVOKESPECIAL && call.owner.equals(node.name) && !call.name.equals("<init>");
                    boolean privateSelf = node.methods.stream().anyMatch(m -> m.name.equals(call.name) && m.desc.equals(call.desc) && (m.access & Opcodes.ACC_PRIVATE) != 0);
                    assertTrue(!selfSpecial || privateSelf, "자기 자신을 가리키는 super 호출이 남았습니다: " + method.name + " -> " + call.name);
                    assertTrue(session.decompiler().aliases().originalOf(call.name, call.desc).isEmpty(),
                            "jadx 별칭 이름이 남았습니다: " + call.owner + "." + call.name);
                    assertTrue(!call.owner.startsWith("defpackage/"), "defpackage 참조가 남았습니다: " + call.owner);
                }
            }
            System.out.println("병합 바이트코드 확인 완료: " + node.name + " (상위 클래스 " + node.superName + ")");
        }
    }

    private static String insertBeforeLastBrace(String text, String snippet) {
        int closing = text.lastIndexOf('}');
        return text.substring(0, closing) + "\n" + snippet + text.substring(closing);
    }

    private static Path sample(String property) {
        String value = System.getProperty(property, "");
        Assumptions.assumeTrue(!value.isBlank() && Files.exists(Paths.get(value)), property + " 미지정");
        return Paths.get(value);
    }
}
