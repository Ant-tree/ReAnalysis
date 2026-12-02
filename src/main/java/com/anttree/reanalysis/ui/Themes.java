package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.settings.AppSettings;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Theme;

import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.io.InputStream;

/**
 * FlatLaf 테마와 코드 편집기 색 구성을 맞춰 적용한다.
 */
public final class Themes {

    public static final Color SUCCESS = new Color(0x4CAF50);
    public static final Color WARNING = new Color(0xE0A030);
    public static final Color ERROR = new Color(0xE05555);

    private static AppSettings.Theme current = AppSettings.Theme.DARK;

    private Themes() {
    }

    public static void apply(AppSettings.Theme theme) {
        current = theme;
        if (theme == AppSettings.Theme.LIGHT) {
            FlatLightLaf.setup();
        } else {
            FlatDarkLaf.setup();
        }
        UIManager.put("TabbedPane.showTabSeparators", true);
        UIManager.put("Tree.showDefaultIcons", false);
        UIManager.put("ScrollBar.showButtons", false);
        UIManager.put("Component.arc", 6);
        UIManager.put("Button.arc", 6);
        FlatLaf.updateUI();
    }

    public static boolean isDark() {
        return current == AppSettings.Theme.DARK;
    }

    public static Font codeFont() {
        return new Font(Font.MONOSPACED, Font.PLAIN, 13);
    }

    public static void applyEditorTheme(RSyntaxTextArea textArea) {
        String resource = isDark()
                ? "/org/fife/ui/rsyntaxtextarea/themes/dark.xml"
                : "/org/fife/ui/rsyntaxtextarea/themes/idea.xml";
        try (InputStream input = RSyntaxTextArea.class.getResourceAsStream(resource)) {
            if (input != null) {
                Theme.load(input).apply(textArea);
            }
        } catch (IOException e) {
            AppLog.warn(Messages.get("themes.log.editorthemefailed", e.getMessage()));
        }
        textArea.setFont(codeFont());
    }
}
