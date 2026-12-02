package com.anttree.reanalysis.ui.dialog;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.sign.SigningCredentials;
import com.anttree.reanalysis.sign.SigningKey;
import com.anttree.reanalysis.sign.SigningProfile;
import com.anttree.reanalysis.sign.SigningProfileStore;
import com.anttree.reanalysis.ui.Dialogs;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

/**
 * 서명 정보 추가/편집 폼. 저장하기 전에 키스토어와 비밀번호가 맞는지 확인한다.
 */
final class SigningProfileForm {

    private final SigningProfileStore store;

    SigningProfileForm(SigningProfileStore store) {
        this.store = store;
    }

    /**
     * @param existing 편집할 서명 정보. 새로 추가하면 null
     */
    SigningProfile show(Component owner, SigningProfile existing, String initialKeystore) {
        JTextField name = new JTextField(existing == null ? "" : existing.name(), 28);
        JTextField keystore = new JTextField(existing == null ? value(initialKeystore) : existing.keystorePath(), 28);
        JPasswordField storePassword = new JPasswordField(20);
        JComboBox<String> alias = new JComboBox<>();
        alias.setEditable(true);
        if (existing != null) {
            alias.setSelectedItem(existing.alias());
        }
        JPasswordField keyPassword = new JPasswordField(20);
        keyPassword.putClientProperty("JTextField.placeholderText", Messages.get("signingprofile.keypassword.placeholder"));
        JCheckBox savePasswords = new JCheckBox(Messages.get("signingprofile.savepasswords"), existing != null && existing.hasSavedPasswords());
        JButton loadAliases = new JButton(Messages.get("signingprofile.loadaliases"));
        loadAliases.addActionListener(event -> fillAliases(owner, keystore, storePassword, alias));
        JPanel aliasPanel = new JPanel(new BorderLayout(4, 0));
        aliasPanel.add(alias, BorderLayout.CENTER);
        aliasPanel.add(loadAliases, BorderLayout.EAST);

        Form form = new Form()
                .add(Messages.get("signingprofile.name"), name)
                .add(Messages.get("signingprofile.keystore"), Form.withBrowse(keystore, false))
                .add(Messages.get("signingprofile.storepassword"), storePassword)
                .add(Messages.get("signingprofile.alias"), aliasPanel)
                .add(Messages.get("signingprofile.keypassword"), keyPassword)
                .add("", savePasswords)
                .note(Messages.get("signingprofile.note.passwords"));

        while (JOptionPane.showConfirmDialog(owner, form, existing == null ? Messages.get("signingprofile.title.add") : Messages.get("signingprofile.title.edit"),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            String aliasValue = alias.getSelectedItem() == null ? "" : alias.getSelectedItem().toString().trim();
            char[] enteredStorePassword = storePassword.getPassword();
            char[] enteredKeyPassword = keyPassword.getPassword();
            try {
                validate(name.getText(), keystore.getText(), aliasValue, enteredStorePassword, enteredKeyPassword);
                SigningProfile profile = existing == null
                        ? new SigningProfile(name.getText().trim(), keystore.getText().trim(), aliasValue)
                        : existing;
                profile.update(name.getText().trim(), keystore.getText().trim(), aliasValue);
                if (existing == null) {
                    store.add(profile);
                }
                if (savePasswords.isSelected()) {
                    store.savePasswords(profile, enteredStorePassword, enteredKeyPassword);
                } else {
                    store.forgetPasswords(profile);
                }
                return profile;
            } catch (ReAnalysisException e) {
                Dialogs.error(owner, e.getMessage());
            } finally {
                Arrays.fill(enteredStorePassword, '\0');
                Arrays.fill(enteredKeyPassword, '\0');
            }
        }
        return null;
    }

    private static void validate(
            String name,
            String keystore,
            String alias,
            char[] storePassword,
            char[] keyPassword
    ) {
        if (name.isBlank() || keystore.isBlank() || alias.isBlank()) {
            throw new ReAnalysisException(Messages.get("signingprofile.error.required"));
        }
        try (SigningCredentials credentials = new SigningCredentials(Paths.get(keystore.trim()), alias, storePassword, keyPassword)) {
            SigningKey.load(credentials);
        }
    }

    private static void fillAliases(
            Component owner,
            JTextField keystore,
            JPasswordField storePassword,
            JComboBox<String> alias
    ) {
        char[] password = storePassword.getPassword();
        try {
            List<String> aliases = SigningKey.aliases(Paths.get(keystore.getText().trim()), password);
            alias.removeAllItems();
            aliases.forEach(alias::addItem);
        } catch (ReAnalysisException e) {
            Dialogs.error(owner, e.getMessage());
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private static String value(String text) {
        return text == null ? "" : text;
    }
}
