package com.anttree.reanalysis.common;

import java.util.List;

/**
 * 외부 프로세스 실행 결과.
 */
public final class ProcessResult {

    private final int exitCode;
    private final List<String> lines;

    public ProcessResult(int exitCode, List<String> lines) {
        this.exitCode = exitCode;
        this.lines = List.copyOf(lines);
    }

    public boolean succeeded() {
        return exitCode == 0;
    }

    public int exitCode() {
        return exitCode;
    }

    public List<String> lines() {
        return lines;
    }

    public String output() {
        return String.join(System.lineSeparator(), lines);
    }
}
