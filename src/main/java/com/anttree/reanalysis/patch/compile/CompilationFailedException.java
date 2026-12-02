package com.anttree.reanalysis.patch.compile;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;

/**
 * 패치 소스에 컴파일 오류가 있어 빌드를 진행할 수 없을 때 발생한다.
 */
public final class CompilationFailedException extends ReAnalysisException {

    private final transient CompilationResult result;

    public CompilationFailedException(CompilationResult result) {
        super(Messages.get("compilationfailedexception.message", result.errors().size()));
        this.result = result;
    }

    public CompilationResult result() {
        return result;
    }
}
