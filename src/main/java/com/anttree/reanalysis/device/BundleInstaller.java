package com.anttree.reanalysis.device;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.sign.SigningKey;
import com.android.tools.build.bundletool.androidtools.Aapt2Command;
import com.android.tools.build.bundletool.commands.BuildApksCommand;
import com.android.tools.build.bundletool.commands.InstallApksCommand;
import com.android.tools.build.bundletool.device.DdmlibAdbServer;
import com.android.tools.build.bundletool.model.SigningConfiguration;
import com.google.common.collect.ImmutableList;

import java.nio.file.Path;

/**
 * bundletool로 AAB에서 연결된 디바이스용 APK 세트를 만들고 ADB로 설치한다.
 */
public final class BundleInstaller {

    private final AdbClient adb;
    private final Path aapt2;

    public BundleInstaller(AdbClient adb, Path aapt2) {
        this.adb = adb;
        this.aapt2 = aapt2;
    }

    public void install(
            Path bundle,
            Device device,
            SigningKey key,
            Path workDirectory
    ) {
        Path apks = workDirectory.resolve(bundleBaseName(bundle) + ".apks");
        DdmlibAdbServer adbServer = DdmlibAdbServer.getInstance();
        try {
            adbServer.init(adb.executable());
            AppLog.info("bundletool build-apks: " + device.serial());
            BuildApksCommand.builder()
                    .setBundlePath(bundle)
                    .setOutputFile(apks)
                    .setOverwriteOutput(true)
                    .setAapt2Command(Aapt2Command.createFromExecutablePath(aapt2))
                    .setGenerateOnlyForConnectedDevice(true)
                    .setDeviceId(device.serial())
                    .setAdbPath(adb.executable())
                    .setAdbServer(adbServer)
                    .setSigningConfiguration(SigningConfiguration.builder()
                            .setSignerConfig(key.privateKey(), ImmutableList.copyOf(key.certificates()))
                            .build())
                    .build()
                    .execute();
            AppLog.info("bundletool install-apks: " + apks.getFileName());
            InstallApksCommand.builder()
                    .setApksArchivePath(apks)
                    .setAdbPath(adb.executable())
                    .setAdbServer(adbServer)
                    .setDeviceId(device.serial())
                    .build()
                    .execute();
        } catch (ReAnalysisException e) {
            throw e;
        } catch (RuntimeException e) {
            String message = e.getMessage() == null ? e.toString() : e.getMessage();
            throw new ReAnalysisException(Messages.get("bundleinstaller.install.failed", message) + AdbClient.hintFor(message), e);
        }
    }

    private static String bundleBaseName(Path bundle) {
        String name = bundle.getFileName().toString();
        return name.endsWith(".aab") ? name.substring(0, name.length() - 4) : name;
    }
}
