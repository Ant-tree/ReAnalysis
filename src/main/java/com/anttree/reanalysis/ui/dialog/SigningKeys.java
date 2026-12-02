package com.anttree.reanalysis.ui.dialog;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.sign.SigningCredentials;
import com.anttree.reanalysis.sign.SigningKey;
import com.anttree.reanalysis.sign.SigningProfile;
import com.anttree.reanalysis.sign.SigningProfileStore;

import java.awt.Component;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

/**
 * 서명 정보에서 실제 서명 키를 꺼낸다. 비밀번호가 저장되어 있지 않으면 사용자에게 묻는다.
 */
public final class SigningKeys {

    private static final char[] DEBUG_PASSWORD = "android".toCharArray();
    private static final String DEBUG_ALIAS = "androiddebugkey";

    private SigningKeys() {
    }

    /**
     * UI 스레드에서 호출해야 한다. 사용자가 취소하면 비어 있다.
     */
    public static Optional<SigningKey> resolve(Component owner, SigningProfile profile, SigningProfileStore store) {
        Optional<SigningCredentials> credentials = store.savedCredentials(profile);
        if (credentials.isEmpty()) {
            credentials = PasswordPrompt.ask(owner, profile, store);
        }
        if (credentials.isEmpty()) {
            return Optional.empty();
        }
        try (SigningCredentials opened = credentials.get()) {
            SigningKey key = SigningKey.load(opened);
            AppLog.info(Messages.get("signingkeys.log.using", profile.name()));
            return Optional.of(key);
        }
    }

    /**
     * Android Studio가 만드는 디버그 키스토어(~/.android/debug.keystore). 없으면 비어 있다.
     */
    public static Optional<SigningKey> debugKey() {
        Path keystore = Paths.get(System.getProperty("user.home"), ".android", "debug.keystore");
        if (!Files.isRegularFile(keystore)) {
            return Optional.empty();
        }
        try (SigningCredentials credentials = new SigningCredentials(keystore, DEBUG_ALIAS, DEBUG_PASSWORD, DEBUG_PASSWORD)) {
            AppLog.info(Messages.get("signingkeys.log.debugkey", keystore));
            return Optional.of(SigningKey.load(credentials));
        } catch (RuntimeException e) {
            AppLog.warn(Messages.get("signingkeys.log.debugkeyfailed", e.getMessage()));
            return Optional.empty();
        }
    }
}
