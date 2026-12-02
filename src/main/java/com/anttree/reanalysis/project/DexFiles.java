package com.anttree.reanalysis.project;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * dex 파일 목록. 항상 번호 순서로 정렬되어 있다.
 */
public final class DexFiles {

    private final List<DexFile> files;

    public DexFiles(List<DexFile> files) {
        List<DexFile> sorted = new ArrayList<>(files);
        sorted.sort(Comparator.comparingInt(DexFile::index));
        this.files = List.copyOf(sorted);
    }

    public List<DexFile> asList() {
        return files;
    }

    public List<Path> paths() {
        return files.stream().map(DexFile::path).collect(Collectors.toList());
    }

    public boolean isEmpty() {
        return files.isEmpty();
    }

    public int size() {
        return files.size();
    }

    public Optional<DexFile> find(String name) {
        return files.stream().filter(file -> file.name().equals(name)).findFirst();
    }

    public DexFile require(String name) {
        return find(name).orElseThrow(() -> new ReAnalysisException(Messages.get("dexfiles.missing", name)));
    }

    public DexFile first() {
        if (files.isEmpty()) {
            throw new ReAnalysisException(Messages.get("dexfiles.empty"));
        }
        return files.get(0);
    }

    public int lastIndex() {
        return files.stream().mapToInt(DexFile::index).max().orElse(0);
    }
}
