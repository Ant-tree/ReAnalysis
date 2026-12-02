package com.anttree.reanalysis.reverse;

import jadx.api.JavaClass;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.FieldNode;
import jadx.core.dex.nodes.MethodNode;

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * dex에 들어 있는 클래스 하나. 원본(난독화된 상태 그대로의) 이름을 기준으로 다룬다.
 */
public final class ClassEntry {

    private final JavaClass javaClass;
    private final String rawName;

    public ClassEntry(JavaClass javaClass) {
        this.javaClass = javaClass;
        this.rawName = javaClass.getClassNode().getClassInfo().getRawName();
    }

    public JavaClass javaClass() {
        return javaClass;
    }

    /**
     * JVM 내부 이름(com/example/Outer$Inner).
     */
    public String internalName() {
        return rawName.replace('.', '/');
    }

    /**
     * 점으로 구분한 원본 이름(com.example.Outer$Inner).
     */
    public String rawName() {
        return rawName;
    }

    public String packageName() {
        int dot = rawName.lastIndexOf('.');
        return dot < 0 ? "" : rawName.substring(0, dot);
    }

    public String simpleName() {
        int dot = rawName.lastIndexOf('.');
        return dot < 0 ? rawName : rawName.substring(dot + 1);
    }

    public String dexName() {
        String inputFile = javaClass.getClassNode().getInputFileName();
        if (inputFile == null || inputFile.isEmpty()) {
            return "unknown";
        }
        return Paths.get(inputFile).getFileName().toString();
    }

    public boolean isInner() {
        return javaClass.getClassNode().isInner();
    }

    public boolean isInterface() {
        return javaClass.getClassNode().getAccessFlags().isInterface();
    }

    /**
     * 디컴파일 코드를 보여줄 때 사용하는 최상위 클래스. 내부 클래스는 바깥 클래스의 코드 안에 포함된다.
     */
    public JavaClass codeOwner() {
        return javaClass.getTopParentClass();
    }

    public List<MemberEntry> members() {
        ClassNode node = javaClass.getClassNode();
        List<MemberEntry> members = new ArrayList<>();
        for (FieldNode field : node.getFields()) {
            String shortId = field.getFieldInfo().getShortId();
            int separator = shortId.lastIndexOf(':');
            members.add(new MemberEntry(
                    this,
                    MemberKind.FIELD,
                    shortId.substring(0, separator),
                    shortId.substring(separator + 1),
                    field.getAccessFlags().rawValue()
            ));
        }
        for (MethodNode method : node.getMethods()) {
            String shortId = method.getMethodInfo().getShortId();
            int argumentsStart = shortId.indexOf('(');
            members.add(new MemberEntry(
                    this,
                    MemberKind.METHOD,
                    shortId.substring(0, argumentsStart),
                    shortId.substring(argumentsStart),
                    method.getAccessFlags().rawValue()
            ));
        }
        return members;
    }

    @Override
    public String toString() {
        return rawName;
    }
}
