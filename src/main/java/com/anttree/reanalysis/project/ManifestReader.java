package com.anttree.reanalysis.project;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.android.aapt.Resources;
import com.android.apksig.apk.ApkUtils;
import com.android.apksig.util.DataSource;
import com.android.apksig.util.DataSources;
import com.android.tools.build.bundletool.model.AndroidManifest;

import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * APK의 바이너리 XML 매니페스트 또는 AAB의 프로토콜 버퍼 매니페스트를 읽는다.
 */
public final class ManifestReader {

    private static final String BUNDLE_MANIFEST = "base/manifest/AndroidManifest.xml";
    private static final int FALLBACK_MIN_SDK = 21;

    private final InputPackage input;

    public ManifestReader(InputPackage input) {
        this.input = input;
    }

    public ManifestInfo read() {
        try {
            return input.isBundle() ? readBundleManifest() : readApkManifest();
        } catch (IOException | RuntimeException | com.android.apksig.apk.ApkFormatException e) {
            throw new ReAnalysisException(Messages.get("manifestreader.read.failed", e.getMessage()), e);
        }
    }

    private ManifestInfo readApkManifest() throws IOException, com.android.apksig.apk.ApkFormatException {
        try (RandomAccessFile file = new RandomAccessFile(input.path().toFile(), "r")) {
            DataSource source = DataSources.asDataSource(file);
            ByteBuffer manifest = ApkUtils.getAndroidManifest(source);
            String packageName = ApkUtils.getPackageNameFromBinaryAndroidManifest(manifest.duplicate());
            return new ManifestInfo(packageName, apkMinSdk(manifest.duplicate()));
        }
    }

    private int apkMinSdk(ByteBuffer manifest) {
        try {
            return ApkUtils.getMinSdkVersionFromBinaryAndroidManifest(manifest);
        } catch (com.android.apksig.apk.MinSdkVersionException e) {
            AppLog.warn(Messages.get("manifestreader.minsdk.fallback", String.valueOf(FALLBACK_MIN_SDK), e.getMessage()));
            return FALLBACK_MIN_SDK;
        }
    }

    private ManifestInfo readBundleManifest() throws IOException {
        try (ZipFile zip = new ZipFile(input.path().toFile())) {
            ZipEntry entry = zip.getEntry(BUNDLE_MANIFEST);
            if (entry == null) {
                throw new ReAnalysisException(Messages.get("manifestreader.bundle.missing", BUNDLE_MANIFEST));
            }
            try (InputStream stream = zip.getInputStream(entry)) {
                AndroidManifest manifest = AndroidManifest.create(Resources.XmlNode.parseFrom(stream));
                return new ManifestInfo(manifest.getPackageName(), manifest.getMinSdkVersion().orElse(1));
            }
        }
    }
}
