package com.anttree.reanalysis.ui.dialog;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.settings.AndroidSdk;
import com.anttree.reanalysis.settings.AppSettings;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.tools.ToolProvider;
import java.awt.Component;
import java.nio.file.Path;

/**
 * 환경 설정 대화 상자.
 */
public final class SettingsDialog {

    private final AppSettings settings;
    private final Path defaultWorkspaceRoot;

    public SettingsDialog(AppSettings settings, Path defaultWorkspaceRoot) {
        this.settings = settings;
        this.defaultWorkspaceRoot = defaultWorkspaceRoot;
    }

    /**
     * @return 사용자가 저장을 누르면 true. 테마나 언어가 바뀌었는지는 호출한 쪽에서 확인한다.
     */
    public boolean show(Component owner) {
        JTextField sdkPath = new JTextField(value(settings.androidSdkPath()), 32);
        JTextField workspaceRoot = new JTextField(value(settings.workspaceRoot()), 32);
        workspaceRoot.putClientProperty("JTextField.placeholderText", defaultWorkspaceRoot.toString());
        JCheckBox fullRoundTrip = new JCheckBox(Messages.get("settings.fullroundtrip.check"), settings.fullDexRoundTrip());
        JCheckBox eclipseCompiler = new JCheckBox(Messages.get("settings.compiler.check"), settings.preferEclipseCompiler());
        JComboBox<AppSettings.Theme> theme = new JComboBox<>(AppSettings.Theme.values());
        theme.setSelectedItem(settings.theme());
        JComboBox<AppSettings.Language> language = new JComboBox<>(AppSettings.Language.values());
        language.setRenderer(new LanguageRenderer());
        language.setSelectedItem(settings.language());

        Form form = new Form()
                .add("Android SDK", Form.withBrowse(sdkPath, true))
                .note(Messages.get("settings.note.sdk")
                        + AndroidSdk.detectDefaultLocation().map(path -> Messages.get("settings.note.sdk.detected", path)).orElse(""))
                .add(Messages.get("settings.workspace"), Form.withBrowse(workspaceRoot, true))
                .note(Messages.get("settings.note.workspace"))
                .add(Messages.get("settings.fullroundtrip"), fullRoundTrip)
                .note(Messages.get("settings.note.fullroundtrip"))
                .add(Messages.get("settings.compiler"), eclipseCompiler)
                .note(ToolProvider.getSystemJavaCompiler() == null
                        ? Messages.get("settings.note.compiler.ecjonly")
                        : Messages.get("settings.note.compiler.javac"))
                .add(Messages.get("settings.theme"), theme)
                .add(Messages.get("settings.language"), language);

        int answer = JOptionPane.showConfirmDialog(owner, form, Messages.get("settings.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return false;
        }
        settings.changeAndroidSdkPath(blankToNull(sdkPath.getText()));
        settings.changeWorkspaceRoot(blankToNull(workspaceRoot.getText()));
        settings.changeFullDexRoundTrip(fullRoundTrip.isSelected());
        settings.changePreferEclipseCompiler(eclipseCompiler.isSelected());
        settings.changeTheme((AppSettings.Theme) theme.getSelectedItem());
        settings.changeLanguage((AppSettings.Language) language.getSelectedItem());
        return true;
    }

    private static String languageLabel(AppSettings.Language language) {
        switch (language) {
            case KOREAN:
                return Messages.get("settings.language.korean");
            case ENGLISH:
                return Messages.get("settings.language.english");
            default:
                return Messages.get("settings.language.system");
        }
    }

    private static String value(String text) {
        return text == null ? "" : text;
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    /**
     * 언어 선택 상자에 현재 화면 언어로 된 이름을 보여준다.
     */
    private static final class LanguageRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean selected,
                boolean focused
        ) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof AppSettings.Language) {
                setText(languageLabel((AppSettings.Language) value));
            }
            return this;
        }
    }
}
