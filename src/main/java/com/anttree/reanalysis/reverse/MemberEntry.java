package com.anttree.reanalysis.reverse;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 클래스의 메서드 또는 필드. 이름과 JVM 디스크립터로 식별한다.
 */
public final class MemberEntry {

    private final ClassEntry owner;
    private final MemberKind kind;
    private final String name;
    private final String descriptor;
    private final int access;

    public MemberEntry(
            ClassEntry owner,
            MemberKind kind,
            String name,
            String descriptor,
            int access
    ) {
        this.owner = owner;
        this.kind = kind;
        this.name = name;
        this.descriptor = descriptor;
        this.access = access;
    }

    public ClassEntry owner() {
        return owner;
    }

    public MemberKind kind() {
        return kind;
    }

    public String name() {
        return name;
    }

    public String descriptor() {
        return descriptor;
    }

    public int access() {
        return access;
    }

    public boolean isMethod() {
        return kind == MemberKind.METHOD;
    }

    public boolean isConstructor() {
        return "<init>".equals(name) || "<clinit>".equals(name);
    }

    public boolean isSynthetic() {
        return (access & Opcodes.ACC_SYNTHETIC) != 0;
    }

    public boolean isStatic() {
        return (access & Opcodes.ACC_STATIC) != 0;
    }

    /**
     * jadx의 shortId 형식(메서드: name(args)ret, 필드: name:type).
     */
    public String shortId() {
        return isMethod() ? name + descriptor : name + ":" + descriptor;
    }

    public String displayText() {
        String modifiers = Modifier.toString(access & (Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE | Modifier.STATIC));
        String prefix = modifiers.isEmpty() ? "" : modifiers + " ";
        if (!isMethod()) {
            return prefix + name + " : " + simpleTypeName(Type.getType(descriptor));
        }
        Type methodType = Type.getMethodType(descriptor);
        String arguments = Arrays.stream(methodType.getArgumentTypes())
                .map(MemberEntry::simpleTypeName)
                .collect(Collectors.joining(", "));
        return prefix + name + "(" + arguments + ") : " + simpleTypeName(methodType.getReturnType());
    }

    @Override
    public String toString() {
        return displayText();
    }

    private static String simpleTypeName(Type type) {
        String className = type.getClassName();
        int dot = className.lastIndexOf('.');
        return dot < 0 ? className : className.substring(dot + 1);
    }
}
