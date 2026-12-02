package com.anttree.reanalysis.patch.compile;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 패치 소스 컴파일 결과.
 */
public final class CompilationResult {

    private final boolean success;
    private final List<CompileDiagnostic> diagnostics;
    private final Path classesDirectory;
    private final String compilerName;

    public CompilationResult(
            boolean success,
            List<CompileDiagnostic> diagnostics,
            Path classesDirectory,
            String compilerName
    ) {
        this.success = success;
        this.diagnostics = List.copyOf(diagnostics);
        this.classesDirectory = classesDirectory;
        this.compilerName = compilerName;
    }

    public boolean isSuccess() {
        return success;
    }

    public List<CompileDiagnostic> diagnostics() {
        return diagnostics;
    }

    public List<CompileDiagnostic> errors() {
        return diagnostics.stream().filter(CompileDiagnostic::isError).collect(Collectors.toList());
    }

    public Path classesDirectory() {
        return classesDirectory;
    }

    public String compilerName() {
        return compilerName;
    }
}
