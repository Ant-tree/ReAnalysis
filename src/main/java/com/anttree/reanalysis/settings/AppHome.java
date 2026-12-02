package com.anttree.reanalysis.settings;

import com.anttree.reanalysis.common.FileOperations;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 사용자별 설정, 서명 정보, 작업 공간이 저장되는 루트 디렉터리(~/.reanalysis).
 */
public final class AppHome {

    private final Path root;

    public AppHome(Path root) {
        this.root = FileOperations.createDirectories(root);
    }

    public static AppHome userDefault() {
        String override = System.getProperty("reanalysis.home");
        if (override != null && !override.isBlank()) {
            return new AppHome(Paths.get(override));
        }
        return new AppHome(Paths.get(System.getProperty("user.home"), ".reanalysis"));
    }

    public Path root() {
        return root;
    }

    public Path settingsFile() {
        return root.resolve("settings.json");
    }

    public Path signingProfilesFile() {
        return root.resolve("signing-profiles.json");
    }

    public Path secretKeyFile() {
        return root.resolve("secret.key");
    }

    public Path defaultWorkspaceRoot() {
        return root.resolve("workspaces");
    }

    public Path toolsDirectory() {
        return FileOperations.createDirectories(root.resolve("tools"));
    }
}
