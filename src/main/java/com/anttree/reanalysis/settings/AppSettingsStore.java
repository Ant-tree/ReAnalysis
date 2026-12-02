package com.anttree.reanalysis.settings;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 사용자 설정을 JSON 파일로 저장하고 읽는다.
 */
public final class AppSettingsStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;

    public AppSettingsStore(Path file) {
        this.file = file;
    }

    public AppSettings load() {
        if (!Files.exists(file)) {
            return new AppSettings();
        }
        try {
            AppSettings settings = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), AppSettings.class);
            return settings == null ? new AppSettings() : settings;
        } catch (IOException | JsonParseException e) {
            AppLog.warn(Messages.get("appsettingsstore.load.failed", e.getMessage()));
            return new AppSettings();
        }
    }

    public void save(AppSettings settings) {
        try {
            Files.writeString(file, GSON.toJson(settings), StandardCharsets.UTF_8);
        } catch (IOException e) {
            AppLog.error(Messages.get("appsettingsstore.save.failed", e.getMessage()));
        }
    }
}
