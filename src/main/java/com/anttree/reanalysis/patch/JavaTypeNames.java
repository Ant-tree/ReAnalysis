package com.anttree.reanalysis.patch;

import com.anttree.reanalysis.convert.DefaultPackage;
import org.objectweb.asm.Type;

import javax.lang.model.SourceVersion;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * JVM 타입을 Java 소스에서 쓸 수 있는 이름으로 바꾼다.
 * 바깥 클래스가 실제로 존재할 때만 '$'를 '.'로 바꿔 중첩 클래스로 표기한다.
 */
public final class JavaTypeNames {

    private final Predicate<String> classExists;
    private final Map<String, String> cache = new HashMap<>();

    public JavaTypeNames(Predicate<String> classExists) {
        this.classExists = classExists;
    }

    public static boolean isIdentifier(String name) {
        return SourceVersion.isIdentifier(name) && !SourceVersion.isKeyword(name);
    }

    public String sourceName(Type type) {
        if (type.getSort() == Type.ARRAY) {
            return sourceName(type.getElementType()) + "[]".repeat(type.getDimensions());
        }
        if (type.getSort() != Type.OBJECT) {
            return type.getClassName();
        }
        return sourceName(type.getInternalName());
    }

    public String sourceName(String internalName) {
        return cache.computeIfAbsent(internalName, this::resolve);
    }

    /**
     * 같은 패키지 안에서 쓸 단순 이름(Outer.Inner 형식).
     */
    public String nameInPackage(String internalName) {
        String full = sourceName(internalName);
        int slash = internalName.lastIndexOf('/');
        String packagePrefix = slash < 0 ? "" : internalName.substring(0, slash).replace('/', '.') + ".";
        return full.startsWith(packagePrefix) ? full.substring(packagePrefix.length()) : full;
    }

    /**
     * 소스에서 참조할 수 있는 타입인지 확인한다. 익명 클래스나 식별자가 아닌 이름이 섞이면 참조할 수 없다.
     */
    public boolean isReferable(Type type) {
        if (type.getSort() == Type.ARRAY) {
            return isReferable(type.getElementType());
        }
        if (type.getSort() != Type.OBJECT) {
            return true;
        }
        for (String part : sourceName(type.getInternalName()).split("\\.")) {
            if (!isIdentifier(part)) {
                return false;
            }
        }
        return true;
    }

    private String resolve(String internalName) {
        String resolved = resolveNested(internalName);
        return DefaultPackage.isDefaultPackageClass(internalName) ? DefaultPackage.NAME + "." + resolved : resolved;
    }

    private String resolveNested(String internalName) {
        int dollar = internalName.lastIndexOf('$');
        if (dollar <= internalName.lastIndexOf('/') || dollar == internalName.length() - 1) {
            return internalName.replace('/', '.');
        }
        String outer = internalName.substring(0, dollar);
        if (!classExists.test(outer)) {
            return internalName.replace('/', '.');
        }
        return resolveNested(outer) + "." + internalName.substring(dollar + 1);
    }
}
