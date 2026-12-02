package com.anttree.reanalysis.common;

/**
 * 사용자에게 그대로 보여줄 수 있는 메시지를 가진 작업 실패 예외.
 */
public class ReAnalysisException extends RuntimeException {

    public ReAnalysisException(String message) {
        super(message);
    }

    public ReAnalysisException(String message, Throwable cause) {
        super(message, cause);
    }
}
