package com.anttree.reanalysis.convert;

import com.anttree.reanalysis.project.DexFile;

import java.nio.file.Path;
import java.util.Set;

/**
 * dex2jar 변환 결과. 변환에 실패한 클래스는 jar에 들어 있지 않다.
 */
public final class ConvertedJar {

    private final DexFile dex;
    private final Path jarPath;
    private final Set<String> failedClasses;

    public ConvertedJar(DexFile dex, Path jarPath, Set<String> failedClasses) {
        this.dex = dex;
        this.jarPath = jarPath;
        this.failedClasses = Set.copyOf(failedClasses);
    }

    public DexFile dex() {
        return dex;
    }

    public Path jarPath() {
        return jarPath;
    }

    public Set<String> failedClasses() {
        return failedClasses;
    }
}
