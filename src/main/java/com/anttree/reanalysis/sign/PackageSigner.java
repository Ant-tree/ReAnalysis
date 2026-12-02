package com.anttree.reanalysis.sign;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.android.apksig.ApkSigner;

import java.nio.file.Path;
import java.util.List;

/**
 * apksig로 APK(v1/v2/v3) 또는 AAB(v1, JAR 서명)에 서명한다.
 */
public final class PackageSigner {

    private static final String SIGNER_NAME = "CERT";
    private static final int LIBRARY_PAGE_SIZE = 16 * 1024;

    private final SigningKey key;
    private final int minSdkVersion;

    public PackageSigner(SigningKey key, int minSdkVersion) {
        this.key = key;
        this.minSdkVersion = Math.max(1, minSdkVersion);
    }

    public void signApk(Path input, Path output) {
        ApkSigner.Builder builder = baseBuilder(input, output)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .setLibraryPageAlignmentBytes(LIBRARY_PAGE_SIZE);
        sign(builder, "APK");
    }

    /**
     * AAB는 jarsigner와 같은 v1 서명만 사용한다.
     */
    public void signBundle(Path input, Path output) {
        ApkSigner.Builder builder = baseBuilder(input, output)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(false)
                .setV3SigningEnabled(false)
                .setV4SigningEnabled(false);
        sign(builder, "AAB");
    }

    private ApkSigner.Builder baseBuilder(Path input, Path output) {
        ApkSigner.SignerConfig signer = new ApkSigner.SignerConfig.Builder(
                SIGNER_NAME,
                key.privateKey(),
                key.certificates()
        ).build();
        return new ApkSigner.Builder(List.of(signer))
                .setInputApk(input.toFile())
                .setOutputApk(output.toFile())
                .setMinSdkVersion(minSdkVersion)
                .setCreatedBy("ReAnalysis");
    }

    private static void sign(ApkSigner.Builder builder, String kind) {
        try {
            builder.build().sign();
        } catch (Exception e) {
            throw new ReAnalysisException(Messages.get("packagesigner.failed", kind, e.getMessage()), e);
        }
    }
}
