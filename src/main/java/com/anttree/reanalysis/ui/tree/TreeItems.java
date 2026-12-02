package com.anttree.reanalysis.ui.tree;

import com.anttree.reanalysis.common.Messages;

/**
 * 클래스 트리에서 dex와 패키지를 나타내는 항목.
 */
final class TreeItems {

    private TreeItems() {
    }

    static final class DexItem {

        private final String name;
        private final int classCount;

        DexItem(String name, int classCount) {
            this.name = name;
            this.classCount = classCount;
        }

        @Override
        public String toString() {
            return name + "  (" + classCount + ")";
        }
    }

    static final class PackageItem {

        private final String name;

        PackageItem(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name.isEmpty() ? Messages.get("treeitems.defaultpackage") : name;
        }
    }

    /**
     * 펼치기 전까지 멤버를 읽지 않기 위한 자리 표시 항목.
     */
    static final class Placeholder {

        @Override
        public String toString() {
            return "...";
        }
    }
}
