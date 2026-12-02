package com.anttree.reanalysis.reverse;

/**
 * 코드 탐색으로 이동할 클래스와 소스 안의 위치.
 */
public final class NavigationTarget {

    private final ClassEntry classEntry;
    private final int position;

    public NavigationTarget(ClassEntry classEntry, int position) {
        this.classEntry = classEntry;
        this.position = position;
    }

    public ClassEntry classEntry() {
        return classEntry;
    }

    public int position() {
        return Math.max(0, position);
    }
}
