package com.anttree.reanalysis.patch;

import com.anttree.reanalysis.convert.DefaultPackage;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 사용자가 작성하는 패치 Java 소스 파일 하나.
 */
public final class PatchSource {

    private static final Pattern PATCH_TARGET = Pattern.compile("@Patch\\(\\s*(?:value\\s*=\\s*)?\"([^\"]+)\"");

    private final String className;
    private String text;
    private boolean enabled;

    public PatchSource(String className, String text, boolean enabled) {
        this.className = className;
        this.text = text;
        this.enabled = enabled;
    }

    /**
     * 소스 파일이 선언하는 최상위 클래스 이름(점 구분).
     */
    public String className() {
        return className;
    }

    public String simpleName() {
        int dot = className.lastIndexOf('.');
        return dot < 0 ? className : className.substring(dot + 1);
    }

    public String packageName() {
        int dot = className.lastIndexOf('.');
        return dot < 0 ? "" : className.substring(0, dot);
    }

    /**
     * 패키지 디렉터리를 포함한 상대 경로(com/example/Foo_Patch.java).
     */
    public String relativePath() {
        return className.replace('.', '/') + ".java";
    }

    /**
     * 소스의 @Patch 값으로 지정한 대상 클래스(JVM 내부 이름). 패치 클래스가 아니면 비어 있다.
     */
    public Optional<String> patchTarget() {
        Matcher matcher = PATCH_TARGET.matcher(text);
        if (!matcher.find()) {
            return Optional.empty();
        }
        return Optional.of(DefaultPackage.restoreDotted(matcher.group(1).trim()).replace('.', '/'));
    }

    public String text() {
        return text;
    }

    public void changeText(String text) {
        this.text = text;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void changeEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PatchSource)) {
            return false;
        }
        return className.equals(((PatchSource) other).className);
    }

    @Override
    public int hashCode() {
        return Objects.hash(className);
    }

    @Override
    public String toString() {
        return className;
    }
}
