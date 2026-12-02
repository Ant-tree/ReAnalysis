package com.anttree.reanalysis.reverse;

import jadx.core.dex.info.FieldInfo;
import jadx.core.dex.info.MethodInfo;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.FieldNode;
import jadx.core.dex.nodes.MethodNode;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * jadx가 Java 식별자로 쓸 수 없는 멤버 이름(예: Kotlin의 getLambda-3)에 붙인 별칭.
 * 패치 컴파일 때는 별칭으로 참조할 수 있게 하고, 병합할 때 원래 이름으로 되돌린다.
 */
public final class MemberAliases {

    private final Map<String, String> aliasByMember = new HashMap<>();
    private final Map<String, String> aliasBySignature = new HashMap<>();
    private final Set<String> ambiguousSignatures = new HashSet<>();
    private final Map<String, String> originalByAlias = new HashMap<>();

    private MemberAliases() {
    }

    public static MemberAliases collect(ClassCatalog catalog) {
        MemberAliases aliases = new MemberAliases();
        for (ClassEntry entry : catalog.all()) {
            ClassNode node = entry.javaClass().getClassNode();
            for (MethodNode method : node.getMethods()) {
                MethodInfo info = method.getMethodInfo();
                if (info.hasAlias() && !info.getAlias().equals(info.getName())) {
                    String descriptor = info.getShortId().substring(info.getName().length());
                    aliases.register(entry.internalName(), info.getName(), descriptor, info.getAlias());
                }
            }
            for (FieldNode field : node.getFields()) {
                FieldInfo info = field.getFieldInfo();
                if (info.hasAlias() && !info.getAlias().equals(info.getName())) {
                    String descriptor = ":" + info.getShortId().substring(info.getName().length() + 1);
                    aliases.register(entry.internalName(), info.getName(), descriptor, info.getAlias());
                }
            }
        }
        return aliases;
    }

    public boolean isEmpty() {
        return aliasByMember.isEmpty();
    }

    /**
     * @param descriptor 메서드는 "(args)ret", 필드는 ":type"
     */
    public Optional<String> aliasOf(String owner, String name, String descriptor) {
        String exact = aliasByMember.get(owner + "." + name + descriptor);
        if (exact != null) {
            return Optional.of(exact);
        }
        String signature = name + descriptor;
        if (ambiguousSignatures.contains(signature)) {
            return Optional.empty();
        }
        return Optional.ofNullable(aliasBySignature.get(signature));
    }

    public Optional<String> originalOf(String alias, String descriptor) {
        return Optional.ofNullable(originalByAlias.get(alias + descriptor));
    }

    private void register(
            String owner,
            String name,
            String descriptor,
            String alias
    ) {
        aliasByMember.put(owner + "." + name + descriptor, alias);
        String signature = name + descriptor;
        String previous = aliasBySignature.putIfAbsent(signature, alias);
        if (previous != null && !previous.equals(alias)) {
            ambiguousSignatures.add(signature);
        }
        originalByAlias.put(alias + descriptor, name);
    }
}
