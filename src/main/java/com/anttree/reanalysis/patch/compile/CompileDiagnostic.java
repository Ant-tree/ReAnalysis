package com.anttree.reanalysis.patch.compile;

import com.anttree.reanalysis.common.Messages;

/**
 * 컴파일러가 보고한 오류나 경고 한 건.
 */
public final class CompileDiagnostic {

    private final boolean error;
    private final String sourceClassName;
    private final long line;
    private final String message;

    public CompileDiagnostic(
            boolean error,
            String sourceClassName,
            long line,
            String message
    ) {
        this.error = error;
        this.sourceClassName = sourceClassName;
        this.line = line;
        this.message = message;
    }

    public boolean isError() {
        return error;
    }

    /**
     * 진단이 발생한 패치 소스의 클래스 이름. 특정 소스와 관련 없으면 빈 문자열이다.
     */
    public String sourceClassName() {
        return sourceClassName;
    }

    public long line() {
        return line;
    }

    public String message() {
        return message;
    }

    @Override
    public String toString() {
        String location = sourceClassName.isEmpty() ? "" : sourceClassName + (line > 0 ? ":" + line : "") + " ";
        return Messages.get(error ? "compilediagnostic.error" : "compilediagnostic.warning") + " " + location + message;
    }
}
