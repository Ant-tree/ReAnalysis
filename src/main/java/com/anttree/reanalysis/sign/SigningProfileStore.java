package com.anttree.reanalysis.sign;

import com.anttree.reanalysis.common.FileOperations;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 서명 정보 목록을 JSON 파일로 관리한다. 파일은 소유자만 읽을 수 있도록 권한을 제한한다.
 */
public final class SigningProfileStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final SecretCipher cipher;
    private final List<SigningProfile> profiles = new ArrayList<>();

    public SigningProfileStore(Path file, SecretCipher cipher) {
        this.file = file;
        this.cipher = cipher;
        load();
    }

    public List<SigningProfile> all() {
        return List.copyOf(profiles);
    }

    public Optional<SigningProfile> find(String id) {
        return profiles.stream().filter(profile -> profile.id().equals(id)).findFirst();
    }

    public void add(SigningProfile profile) {
        profiles.add(profile);
        save();
    }

    public void update(SigningProfile profile) {
        save();
    }

    public void remove(SigningProfile profile) {
        profiles.remove(profile);
        save();
    }

    public void savePasswords(SigningProfile profile, char[] storePassword, char[] keyPassword) {
        char[] effectiveKeyPassword = keyPassword.length == 0 ? storePassword : keyPassword;
        profile.savePasswords(cipher.encrypt(storePassword), cipher.encrypt(effectiveKeyPassword));
        save();
    }

    public void forgetPasswords(SigningProfile profile) {
        profile.forgetPasswords();
        save();
    }

    /**
     * 저장된 비밀번호로 서명 자격 증명을 만든다. 비밀번호를 저장하지 않았으면 비어 있다.
     */
    public Optional<SigningCredentials> savedCredentials(SigningProfile profile) {
        if (!profile.hasSavedPasswords()) {
            return Optional.empty();
        }
        char[] storePassword = cipher.decrypt(profile.encryptedStorePassword());
        char[] keyPassword = cipher.decrypt(profile.encryptedKeyPassword());
        try {
            return Optional.of(credentials(profile, storePassword, keyPassword));
        } finally {
            java.util.Arrays.fill(storePassword, '\0');
            java.util.Arrays.fill(keyPassword, '\0');
        }
    }

    public SigningCredentials credentials(SigningProfile profile, char[] storePassword, char[] keyPassword) {
        return new SigningCredentials(Paths.get(profile.keystorePath()), profile.alias(), storePassword, keyPassword);
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try {
            List<SigningProfile> loaded = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<List<SigningProfile>>() {
            }.getType());
            if (loaded != null) {
                profiles.addAll(loaded);
            }
        } catch (IOException | RuntimeException e) {
            throw new ReAnalysisException(Messages.get("signingprofilestore.read.failed", file), e);
        }
    }

    private void save() {
        try {
            Files.writeString(file, GSON.toJson(profiles), StandardCharsets.UTF_8);
            FileOperations.restrictToOwner(file);
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("signingprofilestore.save.failed", file), e);
        }
    }
}
