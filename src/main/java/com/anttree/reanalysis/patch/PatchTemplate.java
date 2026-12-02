package com.anttree.reanalysis.patch;

/**
 * 새로 만든 패치 소스의 클래스 이름과 내용.
 */
public final class PatchTemplate {

    private final String className;
    private final String text;

    public PatchTemplate(String className, String text) {
        this.className = className;
        this.text = text;
    }

    public String className() {
        return className;
    }

    public String text() {
        return text;
    }
}
