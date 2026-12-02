package com.anttree.reanalysis.convert;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 여러 jar에서 클래스 바이트코드를 찾는다. 앞에 있는 jar가 우선한다.
 */
public final class ClassPathReader implements Closeable {

    private final List<ZipFile> archives = new ArrayList<>();

    public ClassPathReader(List<Path> jars) {
        for (Path jar : jars) {
            archives.add(open(jar));
        }
    }

    public Optional<byte[]> read(String internalName) {
        String entryName = internalName + ".class";
        for (ZipFile archive : archives) {
            ZipEntry entry = archive.getEntry(entryName);
            if (entry != null) {
                return Optional.of(readEntry(archive, entry));
            }
        }
        return Optional.empty();
    }

    @Override
    public void close() {
        for (ZipFile archive : archives) {
            try {
                archive.close();
            } catch (IOException e) {
                AppLog.warn(Messages.get("classpathreader.close.failed", archive.getName()));
            }
        }
        archives.clear();
    }

    private static ZipFile open(Path jar) {
        try {
            return new ZipFile(jar.toFile());
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("classpathreader.open.failed", jar), e);
        }
    }

    private static byte[] readEntry(ZipFile archive, ZipEntry entry) {
        try (InputStream stream = archive.getInputStream(entry)) {
            return stream.readAllBytes();
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("classpathreader.class.read.failed", entry.getName()), e);
        }
    }
}
