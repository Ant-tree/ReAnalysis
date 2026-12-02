package com.anttree.reanalysis.patch.merge;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.Optional;
import java.util.stream.Collectors;

/**
 * ClassNode의 멤버 조회.
 */
final class Members {

    private Members() {
    }

    static Optional<MethodNode> method(ClassNode owner, String name, String descriptor) {
        return owner.methods.stream()
                .filter(method -> method.name.equals(name) && method.desc.equals(descriptor))
                .findFirst();
    }

    static Optional<FieldNode> field(ClassNode owner, String name) {
        return owner.fields.stream().filter(field -> field.name.equals(name)).findFirst();
    }

    static boolean hasMethodNamed(ClassNode owner, String name) {
        return owner.methods.stream().anyMatch(method -> method.name.equals(name));
    }

    static boolean hasFieldNamed(ClassNode owner, String name) {
        return field(owner, name).isPresent();
    }

    static String overloadsOf(ClassNode owner, String name) {
        return owner.methods.stream()
                .filter(method -> method.name.equals(name))
                .map(method -> method.name + method.desc)
                .collect(Collectors.joining(", "));
    }

    static boolean isStatic(int access) {
        return (access & Opcodes.ACC_STATIC) != 0;
    }

    static boolean isSynthetic(int access) {
        return (access & Opcodes.ACC_SYNTHETIC) != 0;
    }

    static boolean isBridge(int access) {
        return (access & Opcodes.ACC_BRIDGE) != 0;
    }

    static boolean hasNoBody(int access) {
        return (access & (Opcodes.ACC_NATIVE | Opcodes.ACC_ABSTRACT)) != 0;
    }

    /**
     * 대상 클래스에 없는 새 이름을 만든다.
     */
    static String uniqueMethodName(ClassNode owner, String base) {
        String candidate = base;
        for (int suffix = 2; hasMethodNamed(owner, candidate); suffix++) {
            candidate = base + suffix;
        }
        return candidate;
    }
}
