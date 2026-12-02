package com.anttree.reanalysis.ui.editor;

import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.ui.tree.GlyphIcon;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import javax.swing.Icon;
import javax.swing.JComponent;

/**
 * 클래스의 Smali(dex 바이트코드) 표현을 보여주는 읽기 전용 탭.
 */
public final class SmaliTab implements EditorTab {

    private final ClassEntry entry;
    private final CodeEditorPanel editor = new CodeEditorPanel(SyntaxConstants.SYNTAX_STYLE_NONE, false);

    public SmaliTab(ClassEntry entry, String smali) {
        this.entry = entry;
        editor.setText(smali);
    }

    public static String keyOf(ClassEntry entry) {
        return "smali:" + entry.codeOwner().getRawName();
    }

    @Override
    public String key() {
        return keyOf(entry);
    }

    @Override
    public String title() {
        return entry.simpleName() + " (smali)";
    }

    @Override
    public String tooltip() {
        return entry.rawName() + " smali (" + entry.dexName() + ")";
    }

    @Override
    public Icon icon() {
        return GlyphIcon.CLASS;
    }

    @Override
    public JComponent component() {
        return editor;
    }

    @Override
    public void showFindBar() {
        editor.showFindBar();
    }
}
