package com.anttree.reanalysis.convert;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ProgressSink;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.project.DexFile;
import com.anttree.reanalysis.project.DexFiles;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * dex별 dex2jar 변환 결과 모음. 패치 컴파일의 클래스패스와 병합 대상 클래스의 원본으로 사용한다.
 */
public final class ClassJars {

    private final Map<String, ConvertedJar> byDexName;

    private ClassJars(Map<String, ConvertedJar> byDexName) {
        this.byDexName = byDexName;
    }

    public static ClassJars convertAll(DexFiles dexFiles, Path jarDirectory, ProgressSink progress) {
        int threads = Math.max(1, Math.min(dexFiles.size(), Runtime.getRuntime().availableProcessors() / 2));
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        DexToJarConverter converter = new DexToJarConverter();
        AtomicInteger done = new AtomicInteger();
        progress.step(Messages.get("classjars.step.convert"));
        try {
            List<Future<ConvertedJar>> futures = new ArrayList<>();
            for (DexFile dex : dexFiles.asList()) {
                futures.add(executor.submit(() -> {
                    ConvertedJar converted = converter.convert(dex, jarDirectory);
                    progress.progress(done.incrementAndGet(), dexFiles.size());
                    return converted;
                }));
            }
            return new ClassJars(collect(futures));
        } finally {
            executor.shutdown();
        }
    }

    public ConvertedJar of(DexFile dex) {
        ConvertedJar jar = byDexName.get(dex.name());
        if (jar == null) {
            throw new ReAnalysisException(Messages.get("classjars.output.missing", dex.name()));
        }
        return jar;
    }

    public List<Path> jarPaths() {
        return byDexName.values().stream().map(ConvertedJar::jarPath).collect(Collectors.toList());
    }

    public List<Path> jarPathsExcept(DexFile dex) {
        return byDexName.values().stream()
                .filter(jar -> !jar.dex().equals(dex))
                .map(ConvertedJar::jarPath)
                .collect(Collectors.toList());
    }

    private static Map<String, ConvertedJar> collect(List<Future<ConvertedJar>> futures) {
        Map<String, ConvertedJar> result = new LinkedHashMap<>();
        for (Future<ConvertedJar> future : futures) {
            ConvertedJar jar = await(future);
            result.put(jar.dex().name(), jar);
        }
        return result;
    }

    private static ConvertedJar await(Future<ConvertedJar> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ReAnalysisException(Messages.get("classjars.interrupted"), e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof ReAnalysisException) {
                throw (ReAnalysisException) cause;
            }
            throw new ReAnalysisException(Messages.get("classjars.failed", cause.getMessage()), cause);
        }
    }
}
