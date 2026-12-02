package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.settings.AppSettings;
import com.anttree.reanalysis.sign.SigningKey;
import com.anttree.reanalysis.sign.SigningProfile;
import com.anttree.reanalysis.sign.SigningProfileStore;
import com.anttree.reanalysis.ui.dialog.SigningKeys;

import java.awt.Component;
import java.util.Optional;

/**
 * 툴바에서 선택한 서명 정보로 서명 키를 준비한 결과. 사용자가 비밀번호 입력을 취소할 수 있다.
 */
final class SigningChoice {

    private final boolean cancelled;
    private final SigningKey key;

    private SigningChoice(boolean cancelled, SigningKey key) {
        this.cancelled = cancelled;
        this.key = key;
    }

    static SigningChoice resolve(Component owner, AppSettings settings, SigningProfileStore store) {
        String profileId = settings.selectedSigningProfileId();
        Optional<SigningProfile> profile = profileId == null ? Optional.empty() : store.find(profileId);
        if (profile.isEmpty()) {
            return new SigningChoice(false, null);
        }
        try {
            return SigningKeys.resolve(owner, profile.get(), store)
                    .map(key -> new SigningChoice(false, key))
                    .orElseGet(() -> new SigningChoice(true, null));
        } catch (ReAnalysisException e) {
            Dialogs.error(owner, e.getMessage());
            return new SigningChoice(true, null);
        }
    }

    boolean isCancelled() {
        return cancelled;
    }

    Optional<SigningKey> key() {
        return Optional.ofNullable(key);
    }
}
