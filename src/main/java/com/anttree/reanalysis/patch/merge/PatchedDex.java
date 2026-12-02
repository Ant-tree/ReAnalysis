package com.anttree.reanalysis.patch.merge;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * dex 하나에 들어갈 패치 결과 클래스(교체된 클래스와 새 클래스).
 */
public final class PatchedDex {

    private final String dexName;
    private final Map<String, byte[]> classes = new TreeMap<>();

    public PatchedDex(String dexName) {
        this.dexName = dexName;
    }

    void put(String internalName, byte[] bytes) {
        classes.put(internalName, bytes);
    }

    public String dexName() {
        return dexName;
    }

    /**
     * JVM 내부 이름과 클래스 바이트코드.
     */
    public Map<String, byte[]> classes() {
        return Collections.unmodifiableMap(classes);
    }

    public Set<String> classNames() {
        return Collections.unmodifiableSet(classes.keySet());
    }
}
