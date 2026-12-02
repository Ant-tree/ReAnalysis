package com.anttree.reanalysis.convert;

/**
 * 기본(이름 없는) 패키지 클래스를 Java 소스에서 다루기 위한 규칙.
 * Java는 이름 있는 패키지에서 기본 패키지 클래스를 참조할 수 없으므로,
 * jadx와 같이 'defpackage' 패키지에 있는 것처럼 다루고 병합할 때 원래 이름으로 되돌린다.
 */
public final class DefaultPackage {

    public static final String NAME = "defpackage";
    public static final String INTERNAL_PREFIX = NAME + "/";

    private DefaultPackage() {
    }

    public static boolean isDefaultPackageClass(String internalName) {
        return internalName.indexOf('/') < 0;
    }

    /**
     * 기본 패키지 클래스 이름을 defpackage 아래로 옮긴 이름.
     */
    public static String relocate(String internalName) {
        return isDefaultPackageClass(internalName) ? INTERNAL_PREFIX + internalName : internalName;
    }

    /**
     * defpackage 아래에 있는 클래스 이름을 원래(기본 패키지) 이름으로 되돌린다.
     */
    public static String restore(String internalName) {
        if (internalName.startsWith(INTERNAL_PREFIX) && internalName.indexOf('/', INTERNAL_PREFIX.length()) < 0) {
            return internalName.substring(INTERNAL_PREFIX.length());
        }
        return internalName;
    }

    /**
     * 점으로 구분한 이름(defpackage.j3)을 원래 이름(j3)으로 되돌린다.
     */
    public static String restoreDotted(String className) {
        return className.startsWith(NAME + ".") && className.indexOf('.', NAME.length() + 1) < 0
                ? className.substring(NAME.length() + 1)
                : className;
    }
}
