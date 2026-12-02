package com.anttree.reanalysis.ui.editor;

import javax.swing.Icon;
import javax.swing.JComponent;

/**
 * 편집기 영역의 탭 하나.
 */
public interface EditorTab {

    /**
     * 같은 내용을 두 번 열지 않기 위한 식별자.
     */
    String key();

    String title();

    String tooltip();

    Icon icon();

    JComponent component();

    void showFindBar();

    default boolean isDirty() {
        return false;
    }

    /**
     * 변경 내용을 저장한다. 저장할 것이 없으면 아무것도 하지 않는다.
     */
    default void save() {
    }

    /**
     * 제목(변경 표시)이 바뀌었을 때 호출할 콜백을 등록한다.
     */
    default void onTitleChanged(Runnable callback) {
    }
}
