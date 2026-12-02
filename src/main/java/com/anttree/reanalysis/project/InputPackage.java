package com.anttree.reanalysis.project;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

/**
 * 분석 대상 APK 또는 AAB 파일.
 */
public final class InputPackage {

    private static final String BUNDLE_CONFIG = "BundleConfig.pb";

    private final Path path;
    private final PackageType type;

    private InputPackage(Path path, PackageType type) {
        this.path = path;
        this.type = type;
    }

    public static InputPackage open(Path path) {
        if (!Files.isRegularFile(path)) {
            throw new ReAnalysisException(Messages.get("inputpackage.notfound", path));
        }
        return new InputPackage(path.toAbsolutePath().normalize(), detectType(path));
    }

    public Path path() {
        return path;
    }

    public PackageType type() {
        return type;
    }

    public boolean isBundle() {
        return type == PackageType.AAB;
    }

    public String baseName() {
        String fileName = path.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static PackageType detectType(Path path) {
        try (ZipFile zip = new ZipFile(path.toFile())) {
            return zip.getEntry(BUNDLE_CONFIG) != null ? PackageType.AAB : PackageType.APK;
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("inputpackage.notzip", path.getFileName()), e);
        }
    }
}
