package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.build.BuildOutput;
import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.device.AdbClient;
import com.anttree.reanalysis.device.BundleInstaller;
import com.anttree.reanalysis.device.Device;
import com.anttree.reanalysis.session.AnalysisSession;
import com.anttree.reanalysis.settings.AndroidSdk;
import com.anttree.reanalysis.sign.SigningKey;
import com.anttree.reanalysis.ui.dialog.DeviceSelectDialog;
import com.anttree.reanalysis.ui.dialog.SigningKeys;

import java.nio.file.Path;
import java.util.Optional;

/**
 * 빌드 결과를 ADB로 디바이스에 설치한다. AAB는 bundletool로 디바이스용 APK 세트를 만든 뒤 설치한다.
 */
final class InstallFlow {

    private final Workbench workbench;
    private final PatchFlow patchFlow;

    InstallFlow(Workbench workbench, PatchFlow patchFlow) {
        this.workbench = workbench;
        this.patchFlow = patchFlow;
    }

    void install() {
        Optional<AnalysisSession> session = workbench.requireSession();
        if (session.isEmpty()) {
            return;
        }
        Optional<BuildOutput> build = workbench.lastBuild();
        if (build.isEmpty()) {
            if (Dialogs.confirm(workbench.frame(), Messages.get("installflow.confirm.buildfirst"))) {
                patchFlow.build(this::install);
            }
            return;
        }
        AndroidSdk sdk = workbench.context().sdk();
        Optional<Path> adbPath = sdk.adb();
        if (adbPath.isEmpty()) {
            Dialogs.error(workbench.frame(), Messages.get("installflow.error.noadb"));
            return;
        }
        AdbClient adb = new AdbClient(adbPath.get());
        String description = Messages.get(
                "installflow.description",
                build.get().packagePath().getFileName(),
                session.get().manifest().packageName()
        );
        new DeviceSelectDialog(adb).show(workbench.frame(), description).ifPresent(choice -> {
            if (build.get().isBundle()) {
                installBundle(session.get(), build.get(), adb, choice);
            } else {
                installApk(session.get(), build.get(), adb, choice);
            }
        });
    }

    private void installApk(
            AnalysisSession session,
            BuildOutput build,
            AdbClient adb,
            DeviceSelectDialog.Choice choice
    ) {
        if (!build.isSigned()) {
            Dialogs.error(workbench.frame(), Messages.get("installflow.error.unsigned"));
            return;
        }
        String packageName = session.manifest().packageName();
        workbench.tasks().run(Messages.get("installflow.task.apk"), progress -> {
            prepare(adb, choice, packageName);
            progress.step("adb install...");
            adb.install(choice.device(), build.packagePath());
            launchIfRequested(adb, choice, packageName);
            return choice.device();
        }, this::announce);
    }

    private void installBundle(
            AnalysisSession session,
            BuildOutput build,
            AdbClient adb,
            DeviceSelectDialog.Choice choice
    ) {
        Optional<Path> aapt2 = workbench.context().sdk().aapt2();
        if (aapt2.isEmpty()) {
            Dialogs.error(workbench.frame(), Messages.get("installflow.error.noaapt2"));
            return;
        }
        Optional<SigningKey> key = bundleSigningKey();
        if (key.isEmpty()) {
            return;
        }
        String packageName = session.manifest().packageName();
        Path workDirectory = session.workspace().buildDirectory();
        workbench.tasks().run(Messages.get("installflow.task.aab"), progress -> {
            prepare(adb, choice, packageName);
            progress.step(Messages.get("installflow.step.bundletool"));
            new BundleInstaller(adb, aapt2.get()).install(build.packagePath(), choice.device(), key.get(), workDirectory);
            launchIfRequested(adb, choice, packageName);
            return choice.device();
        }, this::announce);
    }

    /**
     * AAB에서 만든 APK에 서명할 키. 툴바에서 고른 서명 정보가 없으면 디버그 키스토어를 사용한다.
     */
    private Optional<SigningKey> bundleSigningKey() {
        SigningChoice signing = SigningChoice.resolve(
                workbench.frame(),
                workbench.context().settings(),
                workbench.context().signingProfiles()
        );
        if (signing.isCancelled()) {
            return Optional.empty();
        }
        Optional<SigningKey> key = signing.key().or(SigningKeys::debugKey);
        if (key.isEmpty()) {
            Dialogs.error(workbench.frame(), Messages.get("installflow.error.nokey"));
        }
        return key;
    }

    private static void prepare(AdbClient adb, DeviceSelectDialog.Choice choice, String packageName) {
        if (!choice.uninstallFirst()) {
            return;
        }
        try {
            adb.uninstall(choice.device(), packageName);
            AppLog.info(Messages.get("installflow.log.uninstalled", packageName));
        } catch (ReAnalysisException e) {
            AppLog.warn(Messages.get("installflow.log.uninstallfailed", e.getMessage()));
        }
    }

    private static void launchIfRequested(AdbClient adb, DeviceSelectDialog.Choice choice, String packageName) {
        if (choice.launchAfterInstall()) {
            adb.launch(choice.device(), packageName);
        }
    }

    private void announce(Device device) {
        AppLog.success(Messages.get("installflow.log.installed", device));
        Dialogs.info(workbench.frame(), Messages.get("installflow.info.installed", device));
    }
}
