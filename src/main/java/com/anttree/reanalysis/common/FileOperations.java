package com.anttree.reanalysis.common;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.stream.Stream;

/**
 * 파일 시스템 공통 작업.
 */
public final class FileOperations {

    private FileOperations() {
    }

    public static void deleteRecursively(Path path) {
        if (!Files.exists(path)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(path)) {
            walk.sorted(Comparator.reverseOrder()).forEach(FileOperations::deleteQuietly);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Path recreateDirectory(Path path) {
        deleteRecursively(path);
        return createDirectories(path);
    }

    public static Path createDirectories(Path path) {
        try {
            return Files.createDirectories(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * 비밀 정보가 들어 있는 파일을 소유자만 읽고 쓸 수 있도록 제한한다. POSIX를 지원하지 않는 파일 시스템에서는 무시한다.
     */
    public static void restrictToOwner(Path path) {
        try {
            Files.setPosixFilePermissions(
                    path,
                    EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
            );
        } catch (UnsupportedOperationException | IOException ignored) {
            path.toFile().setReadable(false, false);
            path.toFile().setReadable(true, true);
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            AppLog.warn(Messages.get("fileoperations.delete.failed", path, e.getMessage()));
        }
    }
}
