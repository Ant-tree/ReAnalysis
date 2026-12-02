package com.anttree.reanalysis.patch.merge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 병합 결과. dex마다 다시 만들어야 하는 클래스 목록을 가진다.
 */
public final class MergeResult {

    private final List<PatchedDex> patchedDexes;

    public MergeResult(Collection<PatchedDex> patchedDexes) {
        this.patchedDexes = List.copyOf(new ArrayList<>(patchedDexes));
    }

    public List<PatchedDex> patchedDexes() {
        return patchedDexes;
    }

    public int classCount() {
        return patchedDexes.stream().mapToInt(dex -> dex.classes().size()).sum();
    }
}
