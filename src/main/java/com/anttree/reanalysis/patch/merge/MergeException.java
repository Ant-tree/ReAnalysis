package com.anttree.reanalysis.patch.merge;

import com.anttree.reanalysis.common.ReAnalysisException;

/**
 * 패치 클래스를 대상 클래스에 병합할 수 없을 때 발생한다.
 */
public final class MergeException extends ReAnalysisException {

    public MergeException(String message) {
        super(message);
    }
}
