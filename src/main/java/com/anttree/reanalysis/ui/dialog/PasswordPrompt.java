package com.anttree.reanalysis.ui.dialog;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.sign.SigningCredentials;
import com.anttree.reanalysis.sign.SigningProfile;
import com.anttree.reanalysis.sign.SigningProfileStore;

import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import java.awt.Component;
import java.util.Arrays;
import java.util.Optional;

/**
 * 비밀번호를 저장하지 않은 서명 정보를 사용할 때 비밀번호를 묻는다.
 */
final class PasswordPrompt {

    private PasswordPrompt() {
    }

    static Optional<SigningCredentials> ask(Component owner, SigningProfile profile, SigningProfileStore store) {
        JPasswordField storePassword = new JPasswordField(20);
        JPasswordField keyPassword = new JPasswordField(20);
        keyPassword.putClientProperty("JTextField.placeholderText", Messages.get("signingprofile.keypassword.placeholder"));
        Form form = new Form()
                .note(Messages.get("passwordprompt.note", profile.name(), profile.keystorePath(), profile.alias()))
                .add(Messages.get("signingprofile.storepassword"), storePassword)
                .add(Messages.get("signingprofile.keypassword"), keyPassword);
        int answer = JOptionPane.showConfirmDialog(owner, form, Messages.get("passwordprompt.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        char[] enteredStorePassword = storePassword.getPassword();
        char[] enteredKeyPassword = keyPassword.getPassword();
        try {
            if (answer != JOptionPane.OK_OPTION) {
                return Optional.empty();
            }
            return Optional.of(store.credentials(profile, enteredStorePassword, enteredKeyPassword));
        } finally {
            Arrays.fill(enteredStorePassword, '\0');
            Arrays.fill(enteredKeyPassword, '\0');
        }
    }
}
