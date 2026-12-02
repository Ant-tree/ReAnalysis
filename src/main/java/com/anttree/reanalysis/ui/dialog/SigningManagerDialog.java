package com.anttree.reanalysis.ui.dialog;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.sign.SigningKey;
import com.anttree.reanalysis.sign.SigningProfile;
import com.anttree.reanalysis.sign.SigningProfileStore;
import com.anttree.reanalysis.ui.Dialogs;
import com.anttree.reanalysis.ui.Themes;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.nio.file.Path;
import java.util.Optional;

/**
 * 서명 정보 목록을 관리하는 대화 상자.
 */
public final class SigningManagerDialog extends JDialog {

    private final SigningProfileStore store;
    private final DefaultListModel<SigningProfile> model = new DefaultListModel<>();
    private final JList<SigningProfile> list = new JList<>(model);
    private final JTextArea details = new JTextArea();

    public SigningManagerDialog(Window owner, SigningProfileStore store) {
        super(owner, Messages.get("signingmanager.title"), ModalityType.APPLICATION_MODAL);
        this.store = store;
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.addListSelectionListener(event -> showDetails());
        details.setEditable(false);
        details.setLineWrap(true);
        details.setFont(Themes.codeFont());
        details.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(list), new JScrollPane(details));
        split.setDividerLocation(240);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(button(Messages.get("signingmanager.add"), this::addProfile));
        buttons.add(button(Messages.get("signingmanager.edit"), this::editProfile));
        buttons.add(button(Messages.get("signingmanager.remove"), this::removeProfile));
        buttons.add(button(Messages.get("signingmanager.inspect"), this::inspect));
        buttons.add(button(Messages.get("signingmanager.createkeystore"), this::createKeystore));
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(buttons, BorderLayout.WEST);
        JPanel closePanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        closePanel.add(button(Messages.get("signingmanager.close"), this::dispose));
        bottom.add(closePanel, BorderLayout.EAST);

        getContentPane().add(split, BorderLayout.CENTER);
        getContentPane().add(bottom, BorderLayout.SOUTH);
        setSize(new Dimension(760, 400));
        setLocationRelativeTo(owner);
        reload(null);
    }

    private void reload(SigningProfile select) {
        model.clear();
        store.all().forEach(model::addElement);
        if (select != null) {
            list.setSelectedValue(select, true);
        } else if (!model.isEmpty()) {
            list.setSelectedIndex(0);
        }
        showDetails();
    }

    private void showDetails() {
        SigningProfile profile = list.getSelectedValue();
        if (profile == null) {
            details.setText(Messages.get("signingmanager.details.empty"));
            return;
        }
        String savedPasswords = profile.hasSavedPasswords()
                ? Messages.get("signingmanager.details.saved.yes")
                : Messages.get("signingmanager.details.saved.no");
        details.setText(Messages.get(
                "signingmanager.details",
                profile.name(),
                profile.keystorePath(),
                profile.alias(),
                savedPasswords
        ) + inspectHint());
    }

    private void addProfile() {
        addProfile(null);
    }

    private void addProfile(String keystore) {
        SigningProfile created = new SigningProfileForm(store).show(this, null, keystore);
        if (created != null) {
            reload(created);
        }
    }

    private void editProfile() {
        SigningProfile selected = list.getSelectedValue();
        if (selected == null) {
            return;
        }
        SigningProfile edited = new SigningProfileForm(store).show(this, selected, null);
        if (edited != null) {
            store.update(edited);
            reload(edited);
        }
    }

    private void removeProfile() {
        SigningProfile selected = list.getSelectedValue();
        if (selected != null && Dialogs.confirm(this, Messages.get("signingmanager.confirm.remove", selected.name()))) {
            store.remove(selected);
            reload(null);
        }
    }

    private void inspect() {
        SigningProfile selected = list.getSelectedValue();
        if (selected == null) {
            return;
        }
        try {
            Optional<SigningKey> key = SigningKeys.resolve(this, selected, store);
            key.ifPresent(value -> details.setText(details.getText().replace(inspectHint(), "")
                    + "\n\n" + value.summary().describe()));
        } catch (ReAnalysisException e) {
            Dialogs.error(this, e.getMessage());
        }
    }

    private void createKeystore() {
        Path created = new KeystoreCreateForm().show(this);
        if (created != null && Dialogs.confirm(this, Messages.get("signingmanager.confirm.register"))) {
            addProfile(created.toString());
        }
    }

    private static String inspectHint() {
        return "\n\n" + Messages.get("signingmanager.details.hint");
    }

    private static JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(event -> action.run());
        return button;
    }
}
