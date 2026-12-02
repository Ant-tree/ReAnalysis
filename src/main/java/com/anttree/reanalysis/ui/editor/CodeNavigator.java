package com.anttree.reanalysis.ui.editor;

import com.anttree.reanalysis.reverse.DecompiledSource;

/**
 * 디컴파일 코드 탭에서 요청한 이동/패치 동작을 처리한다.
 */
public interface CodeNavigator {

    void navigateToDeclaration(DecompiledSource source, int offset);

    void replaceEnclosingMember(DecompiledSource source, int offset);

    void createPatchFor(DecompiledSource source);
}
