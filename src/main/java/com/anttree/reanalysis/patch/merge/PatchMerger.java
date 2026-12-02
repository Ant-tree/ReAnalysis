package com.anttree.reanalysis.patch.merge;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.convert.ClassJars;
import com.anttree.reanalysis.convert.ClassPathReader;
import com.anttree.reanalysis.convert.DefaultPackage;
import com.anttree.reanalysis.project.DexFile;
import com.anttree.reanalysis.project.DexFiles;
import com.anttree.reanalysis.reverse.ClassCatalog;
import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.reverse.MemberAliases;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * 컴파일된 패치를 원본 클래스(dex2jar 결과)에 병합하고, dex별로 다시 만들어야 할 클래스를 모은다.
 * <ul>
 *   <li>@Patch 클래스: 대상 클래스에 멤버를 교체/추가한다.</li>
 *   <li>패치 클래스의 내부/익명 클래스: 대상 클래스의 내부 클래스로 이름을 바꿔 같은 dex에 넣는다.</li>
 *   <li>그 밖의 클래스: @TargetDex로 지정한 dex(지정하지 않으면 같은 파일의 패치 대상 dex)에 새로 넣는다.
 *       기존 클래스와 이름이 같으면 해당 클래스를 통째로 교체한다.</li>
 * </ul>
 */
public final class PatchMerger {

    private static final String HELPER_INFIX = "$ReAnalysis$";
    private static final String SYNTHETIC_SUFFIX = "$rp";

    private final ClassCatalog catalog;
    private final MemberAliases aliases;
    private final ClassJars jars;
    private final DexFiles dexFiles;
    private final Map<String, ClassPathReader> readers = new HashMap<>();
    private int syntheticCounter;

    public PatchMerger(
            ClassCatalog catalog,
            MemberAliases aliases,
            ClassJars jars,
            DexFiles dexFiles
    ) {
        this.catalog = catalog;
        this.aliases = aliases;
        this.jars = jars;
        this.dexFiles = dexFiles;
    }

    public MergeResult merge(Path compiledDirectory) {
        try {
            return mergeAll(CompiledClasses.load(compiledDirectory));
        } finally {
            readers.values().forEach(ClassPathReader::close);
            readers.clear();
        }
    }

    private MergeResult mergeAll(CompiledClasses compiled) {
        Map<String, String> patchTargets = patchTargetsOf(compiled);
        Map<String, ClassNode> targets = new LinkedHashMap<>();
        for (String target : new HashSet<>(patchTargets.values())) {
            targets.put(target, loadOriginal(target));
        }
        PatchRemapper remapper = new PatchRemapper(aliases);
        Set<String> helperNames = new HashSet<>();
        Map<String, String> helperDex = new HashMap<>();
        registerRenames(compiled, patchTargets, targets, remapper, helperNames, helperDex);

        Map<String, String> sourceFileDex = new HashMap<>();
        for (ClassNode node : compiled.all()) {
            String targetName = patchTargets.get(node.name);
            if (targetName == null) {
                continue;
            }
            ClassNode patch = remap(node, remapper);
            new ClassMerger(targets.get(targetName), patch, simpleLabel(node.name)).merge(helperNames);
            sourceFileDex.put(sourceFileKey(node), dexOf(targetName));
        }

        Map<String, PatchedDex> result = new TreeMap<>();
        for (Map.Entry<String, ClassNode> target : targets.entrySet()) {
            output(result, dexOf(target.getKey())).put(target.getKey(), write(target.getValue(), ClassWriter.COMPUTE_MAXS));
        }
        String defaultDex = targets.isEmpty() ? dexFiles.first().name() : dexOf(targets.keySet().iterator().next());
        for (ClassNode node : compiled.all()) {
            if (patchTargets.containsKey(node.name)) {
                continue;
            }
            ClassNode remapped = remap(node, remapper);
            String dex = helperDex.containsKey(node.name)
                    ? helperDex.get(node.name)
                    : standaloneDex(node, sourceFileDex, defaultDex, targets.keySet());
            PatchAnnotations.strip(remapped);
            output(result, dex).put(remapped.name, write(remapped, 0));
        }
        return new MergeResult(result.values());
    }

    private Map<String, String> patchTargetsOf(CompiledClasses compiled) {
        Map<String, String> patchTargets = new LinkedHashMap<>();
        for (ClassNode node : compiled.all()) {
            PatchAnnotations.stringValue(node, PatchAnnotations.PATCH).ifPresent(value -> {
                String target = DefaultPackage.restoreDotted(value.trim()).replace('.', '/');
                if (!catalog.contains(target)) {
                    throw new MergeException(Messages.get("patchmerger.target.missing", simpleLabel(node.name), value));
                }
                patchTargets.put(node.name, target);
            });
        }
        return patchTargets;
    }

    private ClassNode loadOriginal(String internalName) {
        String dexName = dexOf(internalName);
        DexFile dex = dexFiles.require(dexName);
        ClassPathReader reader = readers.computeIfAbsent(dexName, name -> new ClassPathReader(List.of(jars.of(dex).jarPath())));
        byte[] bytes = reader.read(internalName).orElseThrow(() -> new MergeException(
                Messages.get("patchmerger.target.unconverted", internalName, dexName)));
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private void registerRenames(
            CompiledClasses compiled,
            Map<String, String> patchTargets,
            Map<String, ClassNode> targets,
            PatchRemapper remapper,
            Set<String> helperNames,
            Map<String, String> helperDex
    ) {
        for (Map.Entry<String, String> patch : patchTargets.entrySet()) {
            remapper.renameClass(patch.getKey(), patch.getValue());
        }
        for (ClassNode node : compiled.all()) {
            String targetName = patchTargets.get(node.name);
            if (targetName != null) {
                registerSyntheticRenames(node, remapper);
                continue;
            }
            ownerPatchOf(node.name, patchTargets.keySet()).ifPresent(owner -> {
                String target = patchTargets.get(owner);
                String helperName = uniqueClassName(target + HELPER_INFIX + node.name.substring(owner.length() + 1));
                remapper.renameClass(node.name, helperName);
                helperNames.add(helperName);
                helperDex.put(node.name, dexOf(target));
            });
        }
        if (targets.isEmpty()) {
            AppLog.info(Messages.get("patchmerger.standalone.only"));
        }
    }

    private void registerSyntheticRenames(ClassNode patch, PatchRemapper remapper) {
        for (MethodNode method : patch.methods) {
            if (Members.isSynthetic(method.access) && !Members.isBridge(method.access) && !method.name.startsWith("<")) {
                remapper.renameMethod(patch.name, method.name, method.desc, method.name + SYNTHETIC_SUFFIX + (++syntheticCounter));
            }
        }
        for (FieldNode field : patch.fields) {
            if (Members.isSynthetic(field.access)) {
                remapper.renameField(patch.name, field.name, field.desc, field.name + SYNTHETIC_SUFFIX + (++syntheticCounter));
            }
        }
    }

    private static Optional<String> ownerPatchOf(String className, Set<String> patchNames) {
        return patchNames.stream()
                .filter(patch -> className.startsWith(patch + "$"))
                .max((left, right) -> Integer.compare(left.length(), right.length()));
    }

    private String uniqueClassName(String base) {
        String candidate = base;
        for (int suffix = 2; catalog.contains(candidate); suffix++) {
            candidate = base + suffix;
        }
        return candidate;
    }

    private String standaloneDex(
            ClassNode node,
            Map<String, String> sourceFileDex,
            String defaultDex,
            Set<String> patchTargetNames
    ) {
        Optional<String> requested = PatchAnnotations.stringValue(node, PatchAnnotations.TARGET_DEX);
        if (requested.isPresent()) {
            return dexFiles.require(requested.get().trim()).name();
        }
        String originalName = DefaultPackage.restore(node.name);
        Optional<ClassEntry> existing = catalog.find(originalName);
        if (existing.isPresent()) {
            if (patchTargetNames.contains(originalName)) {
                throw new MergeException(Messages.get("patchmerger.conflict", originalName));
            }
            AppLog.warn(Messages.get("patchmerger.replace.whole", originalName.replace('/', '.')));
            return existing.get().dexName();
        }
        return sourceFileDex.getOrDefault(sourceFileKey(node), defaultDex);
    }

    private String dexOf(String internalName) {
        return catalog.find(internalName)
                .map(ClassEntry::dexName)
                .orElseThrow(() -> new MergeException(Messages.get("patchmerger.dex.missing", internalName)));
    }

    private static PatchedDex output(Map<String, PatchedDex> result, String dexName) {
        return result.computeIfAbsent(dexName, PatchedDex::new);
    }

    private static ClassNode remap(ClassNode node, PatchRemapper remapper) {
        ClassNode remapped = new ClassNode();
        node.accept(new ClassRemapper(remapped, remapper));
        return remapped;
    }

    private static byte[] write(ClassNode node, int flags) {
        ClassWriter writer = new ClassWriter(flags);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static String sourceFileKey(ClassNode node) {
        int slash = node.name.lastIndexOf('/');
        String packagePath = slash < 0 ? "" : node.name.substring(0, slash + 1);
        return packagePath + node.sourceFile;
    }

    private static String simpleLabel(String internalName) {
        return internalName.substring(internalName.lastIndexOf('/') + 1);
    }
}
