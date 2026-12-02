package com.anttree.reanalysis.reverse;

import jadx.api.ICodeInfo;
import jadx.api.JavaClass;

/**
 * 디컴파일한 최상위 클래스의 소스 코드.
 */
public final class DecompiledSource {

    private final ClassEntry requested;
    private final JavaClass owner;
    private final ICodeInfo codeInfo;

    public DecompiledSource(ClassEntry requested, JavaClass owner, ICodeInfo codeInfo) {
        this.requested = requested;
        this.owner = owner;
        this.codeInfo = codeInfo;
    }

    public ClassEntry requested() {
        return requested;
    }

    public String code() {
        return codeInfo.getCodeStr();
    }

    public ICodeInfo codeInfo() {
        return codeInfo;
    }

    public String ownerName() {
        return owner.getFullName();
    }

    /**
     * 요청한 클래스가 선언된 위치. 내부 클래스를 요청하면 바깥 클래스 코드 안의 위치를 돌려준다.
     */
    public int requestedPosition() {
        if (requested.javaClass().equals(owner)) {
            return 0;
        }
        return Math.max(0, requested.javaClass().getDefPos());
    }
}
