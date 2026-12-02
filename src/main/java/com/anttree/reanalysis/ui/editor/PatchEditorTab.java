package com.anttree.reanalysis.ui.editor;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.patch.PatchRepository;
import com.anttree.reanalysis.patch.PatchSource;
import com.anttree.reanalysis.patch.compile.CompileDiagnostic;
import com.anttree.reanalysis.ui.tree.GlyphIcon;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import java.awt.Color;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * 패치 Java 소스를 편집하는 탭. Ctrl(맥은 Cmd)+S로 저장하고, 컴파일 오류 줄을 강조한다.
 */
public final class PatchEditorTab implements EditorTab {

    private static final Color ERROR_LINE = new Color(224, 85, 85, 120);

    private final PatchSource source;
    private final PatchRepository repository;
    private final CodeEditorPanel editor = new CodeEditorPanel(SyntaxConstants.SYNTAX_STYLE_JAVA, true);
    private final List<Object> errorHighlights = new ArrayList<>();
    private Runnable titleCallback = () -> {
    };
    private boolean dirty;

    public PatchEditorTab(PatchSource source, PatchRepository repository) {
        this.source = source;
        this.repository = repository;
        editor.setText(source.text());
        RSyntaxTextArea textArea = editor.textArea();
        textArea.getDocument().addDocumentListener(new DirtyTracker());
        int shortcut = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        textArea.registerKeyboardAction(event -> save(), KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut), JComponent.WHEN_FOCUSED);
        extendPopupMenu(textArea.getPopupMenu());
    }

    public static String keyOf(PatchSource source) {
        return "patch:" + source.className();
    }

    public PatchSource source() {
        return source;
    }

    /**
     * 외부(멤버 교체 추가 등)에서 바뀐 소스 내용을 편집기에 반영한다.
     */
    public void reloadFromSource() {
        int caret = editor.textArea().getCaretPosition();
        editor.textArea().setText(source.text());
        editor.textArea().setCaretPosition(Math.min(caret, editor.textArea().getDocument().getLength()));
        markDirty(false);
    }

    public void moveToEnd() {
        editor.moveTo(Math.max(0, editor.text().lastIndexOf('}') - 1));
    }

    public void showDiagnostics(List<CompileDiagnostic> diagnostics) {
        clearDiagnostics();
        RSyntaxTextArea textArea = editor.textArea();
        for (CompileDiagnostic diagnostic : diagnostics) {
            if (!diagnostic.isError() || !diagnostic.sourceClassName().equals(source.className()) || diagnostic.line() <= 0) {
                continue;
            }
            try {
                errorHighlights.add(textArea.addLineHighlight((int) diagnostic.line() - 1, ERROR_LINE));
            } catch (BadLocationException ignored) {
                // 컴파일 후 소스가 줄어든 경우에는 강조하지 않는다.
            }
        }
        diagnostics.stream()
                .filter(diagnostic -> diagnostic.isError() && diagnostic.sourceClassName().equals(source.className()))
                .findFirst()
                .ifPresent(first -> editor.moveToLine((int) first.line() - 1));
    }

    public void clearDiagnostics() {
        for (Object highlight : errorHighlights) {
            editor.textArea().removeLineHighlight(highlight);
        }
        errorHighlights.clear();
    }

    @Override
    public String key() {
        return keyOf(source);
    }

    @Override
    public String title() {
        return (dirty ? "* " : "") + source.simpleName() + ".java";
    }

    @Override
    public String tooltip() {
        return source.isEnabled() ? source.className() : Messages.get("patcheditor.tooltip.disabled", source.className());
    }

    @Override
    public Icon icon() {
        return GlyphIcon.PATCH;
    }

    @Override
    public JComponent component() {
        return editor;
    }

    @Override
    public void showFindBar() {
        editor.showFindBar();
    }

    @Override
    public boolean isDirty() {
        return dirty;
    }

    @Override
    public void save() {
        if (!dirty) {
            return;
        }
        source.changeText(editor.text());
        repository.save(source);
        markDirty(false);
    }

    @Override
    public void onTitleChanged(Runnable callback) {
        this.titleCallback = callback;
    }

    private void markDirty(boolean value) {
        if (dirty != value) {
            dirty = value;
            titleCallback.run();
        }
    }

    private void extendPopupMenu(JPopupMenu menu) {
        JMenu snippets = new JMenu(Messages.get("patcheditor.snippets"));
        snippets.add(snippet(Messages.get("patcheditor.snippet.addmethod"), "    @Add\n    private void newMethod() {\n        \n    }\n"));
        snippets.add(snippet(Messages.get("patcheditor.snippet.addfield"), "    @Add\n    private static int newField = 0;\n"));
        snippets.add(snippet(Messages.get("patcheditor.snippet.replacefield"), "    @Replace\n    private static String fieldName = \"new value\";\n"));
        snippets.add(snippet(Messages.get("patcheditor.snippet.shadowfield"), "    @Shadow\n    private int existingField;\n"));
        snippets.add(snippet(Messages.get("patcheditor.snippet.shadowmethod"), "    @Shadow\n    private native void existingMethod();\n"));
        snippets.add(snippet(Messages.get("patcheditor.snippet.log"), "android.util.Log.d(\"ReAnalysis\", \"message\");"));
        menu.insert(snippets, 0);
        menu.insert(new JPopupMenu.Separator(), 1);
    }

    private JMenuItem snippet(String label, String text) {
        JMenuItem item = new JMenuItem(label);
        item.addActionListener(event -> editor.textArea().replaceSelection(text));
        return item;
    }

    private final class DirtyTracker implements DocumentListener {

        @Override
        public void insertUpdate(DocumentEvent e) {
            markDirty(true);
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            markDirty(true);
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
        }
    }
}
