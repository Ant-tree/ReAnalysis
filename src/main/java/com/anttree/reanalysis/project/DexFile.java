package com.anttree.reanalysis.project;

import java.nio.file.Path;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 패키지에서 추출한 dex 파일. classes.dex는 1번, classes2.dex는 2번이다.
 */
public final class DexFile {

    private static final Pattern DEX_NAME = Pattern.compile("classes(\\d*)\\.dex");

    private final String name;
    private final Path path;

    public DexFile(String name, Path path) {
        this.name = name;
        this.path = path;
    }

    public static boolean isDexName(String fileName) {
        return DEX_NAME.matcher(fileName).matches();
    }

    public static String nameOf(int index) {
        return index == 1 ? "classes.dex" : "classes" + index + ".dex";
    }

    public String name() {
        return name;
    }

    public Path path() {
        return path;
    }

    public int index() {
        Matcher matcher = DEX_NAME.matcher(name);
        if (!matcher.matches() || matcher.group(1).isEmpty()) {
            return 1;
        }
        return Integer.parseInt(matcher.group(1));
    }

    public String jarName() {
        return name.replace(".dex", ".jar");
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof DexFile)) {
            return false;
        }
        return name.equals(((DexFile) other).name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }

    @Override
    public String toString() {
        return name;
    }
}
