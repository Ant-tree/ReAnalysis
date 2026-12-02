package com.anttree.reanalysis.common;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 외부 프로세스를 실행하고 출력 전체를 수집한다.
 */
public final class ProcessRunner {

    private final List<String> command;
    private final Map<String, String> environment;

    public ProcessRunner(List<String> command) {
        this(command, Map.of());
    }

    public ProcessRunner(List<String> command, Map<String, String> environment) {
        this.command = List.copyOf(command);
        this.environment = Map.copyOf(environment);
    }

    public ProcessResult run() {
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.environment().putAll(environment);
        try {
            Process process = builder.start();
            List<String> lines = readAll(process);
            return new ProcessResult(process.waitFor(), lines);
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("processrunner.start.failed", command.get(0)), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ReAnalysisException(Messages.get("processrunner.interrupted", command.get(0)), e);
        }
    }

    private List<String> readAll(Process process) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }
        return lines;
    }
}
