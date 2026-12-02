package com.anttree.reanalysis.patch;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 작업 공간의 patches 디렉터리에 패치 소스를 저장한다. 비활성화 상태는 disabled.json에 기록한다.
 */
public final class PatchRepository {

    private static final Gson GSON = new Gson();
    private static final String DISABLED_FILE = "disabled.json";

    private final Path directory;
    private final List<PatchSource> sources = new ArrayList<>();

    public PatchRepository(Path directory) {
        this.directory = directory;
        reload();
    }

    public List<PatchSource> all() {
        return List.copyOf(sources);
    }

    public List<PatchSource> enabled() {
        return sources.stream().filter(PatchSource::isEnabled).collect(Collectors.toList());
    }

    public Optional<PatchSource> find(String className) {
        return sources.stream().filter(source -> source.className().equals(className)).findFirst();
    }

    public boolean contains(String className) {
        return find(className).isPresent();
    }

    public PatchSource create(String className, String text) {
        if (contains(className)) {
            throw new ReAnalysisException(Messages.get("patchrepository.duplicate", className));
        }
        PatchSource source = new PatchSource(className, text, true);
        sources.add(source);
        sources.sort(Comparator.comparing(PatchSource::className));
        save(source);
        return source;
    }

    public void save(PatchSource source) {
        Path file = directory.resolve(source.relativePath());
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, source.text(), StandardCharsets.UTF_8);
            saveDisabledState();
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("patchrepository.save.failed", file), e);
        }
    }

    public void delete(PatchSource source) {
        sources.remove(source);
        try {
            Files.deleteIfExists(directory.resolve(source.relativePath()));
            saveDisabledState();
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("patchrepository.delete.failed", source.className()), e);
        }
    }

    public void reload() {
        sources.clear();
        Set<String> disabled = loadDisabledState();
        try (Stream<Path> walk = Files.walk(directory)) {
            List<Path> files = walk.filter(path -> path.toString().endsWith(".java")).sorted().collect(Collectors.toList());
            for (Path file : files) {
                String className = classNameOf(file);
                sources.add(new PatchSource(className, Files.readString(file, StandardCharsets.UTF_8), !disabled.contains(className)));
            }
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("patchrepository.list.failed", directory), e);
        }
    }

    private String classNameOf(Path file) {
        String relative = directory.relativize(file).toString().replace('\\', '/');
        return relative.substring(0, relative.length() - ".java".length()).replace('/', '.');
    }

    private Set<String> loadDisabledState() {
        Path file = directory.resolve(DISABLED_FILE);
        if (!Files.exists(file)) {
            return Set.of();
        }
        try {
            Set<String> disabled = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<Set<String>>() {
            }.getType());
            return disabled == null ? Set.of() : disabled;
        } catch (IOException | RuntimeException e) {
            return Set.of();
        }
    }

    private void saveDisabledState() throws IOException {
        Set<String> disabled = sources.stream()
                .filter(source -> !source.isEnabled())
                .map(PatchSource::className)
                .collect(Collectors.toCollection(TreeSet::new));
        Files.writeString(directory.resolve(DISABLED_FILE), GSON.toJson(disabled), StandardCharsets.UTF_8);
    }
}
