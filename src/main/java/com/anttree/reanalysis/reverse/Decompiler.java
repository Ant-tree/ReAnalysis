package com.anttree.reanalysis.reverse;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.project.DexFiles;
import jadx.api.ICodeInfo;
import jadx.api.JadxArgs;
import jadx.api.JadxDecompiler;
import jadx.api.JavaClass;
import jadx.api.JavaField;
import jadx.api.JavaMethod;
import jadx.api.JavaNode;
import jadx.api.plugins.JadxPlugin;
import jadx.api.plugins.loader.JadxPluginLoader;
import jadx.plugins.input.dex.DexInputPlugin;

import java.io.Closeable;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * jadx 기반 디컴파일러. 원본 이름을 유지하도록 난독화 해제 기능은 끈다.
 */
public final class Decompiler implements Closeable {

    private final JadxDecompiler jadx;
    private final ClassCatalog catalog;
    private MemberAliases aliases;

    private Decompiler(JadxDecompiler jadx) {
        this.jadx = jadx;
        this.catalog = new ClassCatalog(jadx.getClassesWithInners().stream()
                .map(ClassEntry::new)
                .collect(Collectors.toList()));
    }

    public static Decompiler load(DexFiles dexFiles) {
        JadxArgs args = new JadxArgs();
        args.setInputFiles(dexFiles.asList().stream().map(dex -> dex.path().toFile()).collect(Collectors.toList()));
        args.setSkipResources(true);
        args.setShowInconsistentCode(true);
        args.setDeobfuscationOn(false);
        args.setThreadsCount(Math.max(1, Runtime.getRuntime().availableProcessors() / 2));
        args.setPluginLoader(new DexInputPluginLoader());
        JadxDecompiler jadx = new JadxDecompiler(args);
        try {
            jadx.load();
        } catch (RuntimeException e) {
            jadx.close();
            throw new ReAnalysisException(Messages.get("decompiler.load.failed", e.getMessage()), e);
        }
        return new Decompiler(jadx);
    }

    public ClassCatalog catalog() {
        return catalog;
    }

    /**
     * jadx가 Java 식별자가 아닌 멤버 이름에 붙인 별칭. 처음 요청할 때 모은다.
     */
    public synchronized MemberAliases aliases() {
        if (aliases == null) {
            aliases = MemberAliases.collect(catalog);
        }
        return aliases;
    }

    public DecompiledSource decompile(ClassEntry entry) {
        JavaClass owner = entry.codeOwner();
        ICodeInfo codeInfo = owner.getCodeInfo();
        return new DecompiledSource(entry, owner, codeInfo);
    }

    public String smali(ClassEntry entry) {
        return entry.codeOwner().getSmali();
    }

    /**
     * 디컴파일한 메서드 코드. 클래스가 아직 디컴파일되지 않았으면 먼저 디컴파일한다.
     */
    public Optional<String> methodCode(MemberEntry member) {
        JavaClass owner = member.owner().codeOwner();
        owner.decompile();
        JavaMethod method = member.owner().javaClass().searchMethodByShortId(member.shortId());
        if (method == null) {
            return Optional.empty();
        }
        Optional<String> extracted = MethodSource.extract(owner.getCode(), method.getDefPos(), member.name());
        if (extracted.isPresent()) {
            return extracted;
        }
        String code = method.getCodeStr();
        return MethodSource.isComplete(code, member.name()) ? Optional.of(code) : Optional.empty();
    }

    /**
     * 소스 안에서 해당 멤버가 선언된 위치.
     */
    public Optional<Integer> declarationPosition(MemberEntry member) {
        member.owner().codeOwner().decompile();
        JavaClass owner = member.owner().javaClass();
        if (member.isMethod()) {
            JavaMethod method = owner.searchMethodByShortId(member.shortId());
            return method == null ? Optional.empty() : Optional.of(method.getDefPos());
        }
        return owner.getFields().stream()
                .filter(field -> field.getFieldNode().getFieldInfo().getShortId().equals(member.shortId()))
                .map(JavaField::getDefPos)
                .findFirst();
    }

    /**
     * 코드의 특정 위치에 있는 식별자가 가리키는 선언으로 이동할 대상을 찾는다.
     */
    public Optional<NavigationTarget> declarationAt(DecompiledSource source, int offset) {
        JavaNode node = jadx.getJavaNodeAtPosition(source.codeInfo(), offset);
        return Optional.ofNullable(node).flatMap(this::navigationTargetOf);
    }

    /**
     * 코드의 특정 위치를 감싸고 있는 메서드 또는 필드.
     */
    public Optional<MemberEntry> enclosingMember(DecompiledSource source, int offset) {
        JavaNode node = jadx.getEnclosingNode(source.codeInfo(), offset);
        if (!(node instanceof JavaMethod)) {
            return Optional.empty();
        }
        JavaMethod method = (JavaMethod) node;
        String shortId = method.getMethodNode().getMethodInfo().getShortId();
        return findClass(method.getDeclaringClass())
                .flatMap(owner -> owner.members().stream()
                        .filter(member -> member.shortId().equals(shortId))
                        .findFirst());
    }

    @Override
    public void close() {
        jadx.close();
    }

    private Optional<NavigationTarget> navigationTargetOf(JavaNode node) {
        if (node instanceof JavaClass) {
            return findClass((JavaClass) node).map(entry -> new NavigationTarget(entry, node.getDefPos()));
        }
        JavaClass declaring = node.getDeclaringClass();
        if (declaring == null) {
            return Optional.empty();
        }
        declaring.getTopParentClass().decompile();
        return findClass(declaring).map(entry -> new NavigationTarget(entry, node.getDefPos()));
    }

    private Optional<ClassEntry> findClass(JavaClass javaClass) {
        String internalName = javaClass.getClassNode().getClassInfo().getRawName().replace('.', '/');
        return catalog.find(internalName);
    }

    private static final class DexInputPluginLoader implements JadxPluginLoader {

        @Override
        public List<JadxPlugin> load() {
            return List.of(new DexInputPlugin());
        }

        @Override
        public void close() {
        }
    }
}
