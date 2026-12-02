package com.anttree.reanalysis.reverse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * 원본 클래스 이름과 dex 파일 기준의 클래스 색인.
 */
public final class ClassCatalog {

    private final Map<String, ClassEntry> byInternalName = new LinkedHashMap<>();
    private final Map<String, List<ClassEntry>> byDexName = new TreeMap<>(ClassCatalog::compareDexNames);

    public ClassCatalog(List<ClassEntry> entries) {
        List<ClassEntry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparing(ClassEntry::rawName));
        for (ClassEntry entry : sorted) {
            byInternalName.put(entry.internalName(), entry);
            byDexName.computeIfAbsent(entry.dexName(), name -> new ArrayList<>()).add(entry);
        }
    }

    public Optional<ClassEntry> find(String internalName) {
        return Optional.ofNullable(byInternalName.get(internalName));
    }

    public boolean contains(String internalName) {
        return byInternalName.containsKey(internalName);
    }

    public List<String> dexNames() {
        return new ArrayList<>(byDexName.keySet());
    }

    public List<ClassEntry> classesIn(String dexName) {
        return Collections.unmodifiableList(byDexName.getOrDefault(dexName, List.of()));
    }

    public List<ClassEntry> all() {
        return new ArrayList<>(byInternalName.values());
    }

    public int size() {
        return byInternalName.size();
    }

    private static int compareDexNames(String left, String right) {
        return Integer.compare(dexIndex(left), dexIndex(right)) != 0
                ? Integer.compare(dexIndex(left), dexIndex(right))
                : left.compareTo(right);
    }

    private static int dexIndex(String dexName) {
        String digits = dexName.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? 1 : Integer.parseInt(digits);
    }
}
