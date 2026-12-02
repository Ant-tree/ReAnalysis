package com.anttree.reanalysis.app;

import com.anttree.reanalysis.settings.AndroidSdk;
import com.anttree.reanalysis.settings.AppHome;
import com.anttree.reanalysis.settings.AppSettings;
import com.anttree.reanalysis.settings.AppSettingsStore;
import com.anttree.reanalysis.sign.SecretCipher;
import com.anttree.reanalysis.sign.SigningProfileStore;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 애플리케이션 전역에서 공유하는 설정과 저장소.
 */
public final class AppContext {

    private final AppHome home;
    private final AppSettingsStore settingsStore;
    private final AppSettings settings;
    private final SigningProfileStore signingProfiles;

    public AppContext(AppHome home) {
        this.home = home;
        this.settingsStore = new AppSettingsStore(home.settingsFile());
        this.settings = settingsStore.load();
        this.signingProfiles = new SigningProfileStore(home.signingProfilesFile(), new SecretCipher(home.secretKeyFile()));
        if (settings.androidSdkPath() == null) {
            AndroidSdk.detectDefaultLocation().ifPresent(path -> settings.changeAndroidSdkPath(path.toString()));
        }
    }

    public AppHome home() {
        return home;
    }

    public AppSettings settings() {
        return settings;
    }

    public void saveSettings() {
        settingsStore.save(settings);
    }

    public SigningProfileStore signingProfiles() {
        return signingProfiles;
    }

    public AndroidSdk sdk() {
        return new AndroidSdk(settings.androidSdkPath(), home);
    }

    public Path workspacesRoot() {
        String configured = settings.workspaceRoot();
        return configured == null || configured.isBlank() ? home.defaultWorkspaceRoot() : Paths.get(configured);
    }
}
