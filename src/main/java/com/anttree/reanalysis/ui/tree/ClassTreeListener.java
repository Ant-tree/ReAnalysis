package com.anttree.reanalysis.ui.tree;

import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.reverse.MemberEntry;

/**
 * 클래스 트리에서 사용자가 선택한 동작을 처리한다.
 */
public interface ClassTreeListener {

    void openClass(ClassEntry entry);

    void openSmali(ClassEntry entry);

    void openMember(MemberEntry member);

    void createPatch(ClassEntry entry);

    void replaceMember(MemberEntry member);
}
