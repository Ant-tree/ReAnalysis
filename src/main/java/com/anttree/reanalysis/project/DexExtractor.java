package com.anttree.reanalysis.project;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * APK 루트 또는 AAB의 base/dex/ 아래에 있는 classes*.dex 파일을 작업 공간으로 추출한다.
 */
public final class DexExtractor {

    private final InputPackage input;

    public DexExtractor(InputPackage input) {
        this.input = input;
    }

    public DexFiles extractTo(Path directory) {
        List<DexFile> extracted = new ArrayList<>();
        try (ZipFile zip = new ZipFile(input.path().toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String fileName = dexFileNameOf(entry);
                if (fileName != null) {
                    extracted.add(extract(zip, entry, directory.resolve(fileName)));
                }
            }
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("dexextractor.extract.failed", e.getMessage()), e);
        }
        if (extracted.isEmpty()) {
            throw new ReAnalysisException(Messages.get("dexextractor.notfound"));
        }
        return new DexFiles(extracted);
    }

    private String dexFileNameOf(ZipEntry entry) {
        String prefix = input.type().dexDirectory();
        if (entry.isDirectory() || !entry.getName().startsWith(prefix)) {
            return null;
        }
        String fileName = entry.getName().substring(prefix.length());
        return DexFile.isDexName(fileName) ? fileName : null;
    }

    private DexFile extract(ZipFile zip, ZipEntry entry, Path target) throws IOException {
        try (InputStream stream = zip.getInputStream(entry)) {
            Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return new DexFile(target.getFileName().toString(), target);
    }
}
