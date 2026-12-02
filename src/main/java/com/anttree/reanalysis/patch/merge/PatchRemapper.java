package com.anttree.reanalysis.patch.merge;

import com.anttree.reanalysis.convert.DefaultPackage;
import com.anttree.reanalysis.reverse.MemberAliases;
import org.objectweb.asm.commons.Remapper;

import java.util.HashMap;
import java.util.Map;

/**
 * 패치 클래스 이름을 대상 클래스 이름으로, 패치 클래스의 합성 멤버(람다, 접근자)를 충돌하지 않는 이름으로 바꾼다.
 */
final class PatchRemapper extends Remapper {

    private final Map<String, String> classNames = new HashMap<>();
    private final Map<String, String> memberNames = new HashMap<>();
    private final MemberAliases aliases;

    PatchRemapper(MemberAliases aliases) {
        this.aliases = aliases;
    }

    void renameClass(String from, String to) {
        classNames.put(from, to);
    }

    void renameMethod(
            String owner,
            String name,
            String descriptor,
            String newName
    ) {
        memberNames.put(methodKey(owner, name, descriptor), newName);
    }

    void renameField(
            String owner,
            String name,
            String descriptor,
            String newName
    ) {
        memberNames.put(fieldKey(owner, name, descriptor), newName);
    }

    @Override
    public String map(String internalName) {
        String renamed = classNames.get(internalName);
        if (renamed != null) {
            return renamed;
        }
        String restored = DefaultPackage.restore(internalName);
        return restored.equals(internalName) ? null : restored;
    }

    /**
     * 패치 클래스의 합성 멤버 이름을 바꾸고, jadx 별칭으로 참조한 멤버는 원래 이름으로 되돌린다.
     */
    @Override
    public String mapMethodName(String owner, String name, String descriptor) {
        String renamed = memberNames.get(methodKey(owner, name, descriptor));
        if (renamed != null) {
            return renamed;
        }
        return aliases.originalOf(name, mapMethodDesc(descriptor)).orElse(name);
    }

    @Override
    public String mapFieldName(String owner, String name, String descriptor) {
        String renamed = memberNames.get(fieldKey(owner, name, descriptor));
        if (renamed != null) {
            return renamed;
        }
        return aliases.originalOf(name, ":" + mapDesc(descriptor)).orElse(name);
    }

    private static String methodKey(String owner, String name, String descriptor) {
        return owner + "." + name + descriptor;
    }

    private static String fieldKey(String owner, String name, String descriptor) {
        return owner + "." + name + ":" + descriptor;
    }
}
