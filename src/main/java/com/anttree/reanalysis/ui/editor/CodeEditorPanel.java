package com.anttree.reanalysis.ui.editor;

import com.anttree.reanalysis.ui.Themes;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import java.awt.BorderLayout;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;

/**
 * 구문 강조, 줄 번호, 코드 접기, 찾기 막대를 갖춘 코드 편집기.
 */
public class CodeEditorPanel extends JPanel {

    private final RSyntaxTextArea textArea = new RSyntaxTextArea();
    private final FindBar findBar;

    public CodeEditorPanel(String syntaxStyle, boolean editable) {
        super(new BorderLayout());
        textArea.setSyntaxEditingStyle(syntaxStyle);
        textArea.setCodeFoldingEnabled(true);
        textArea.setAntiAliasingEnabled(true);
        textArea.setEditable(editable);
        textArea.setTabSize(4);
        textArea.setTabsEmulated(true);
        textArea.setMarkOccurrences(true);
        textArea.setHighlightCurrentLine(true);
        Themes.applyEditorTheme(textArea);
        findBar = new FindBar(textArea);
        RTextScrollPane scrollPane = new RTextScrollPane(textArea);
        scrollPane.setLineNumbersEnabled(true);
        scrollPane.setFoldIndicatorEnabled(true);
        add(scrollPane, BorderLayout.CENTER);
        add(findBar, BorderLayout.SOUTH);
        int shortcut = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        textArea.registerKeyboardAction(
                event -> showFindBar(),
                KeyStroke.getKeyStroke(KeyEvent.VK_F, shortcut),
                JComponent.WHEN_FOCUSED
        );
    }

    public RSyntaxTextArea textArea() {
        return textArea;
    }

    public void setText(String text) {
        textArea.setText(text);
        textArea.discardAllEdits();
        textArea.setCaretPosition(0);
    }

    public String text() {
        return textArea.getText();
    }

    public void showFindBar() {
        findBar.showBar();
    }

    /**
     * 위치로 커서를 옮기고 해당 줄이 화면 위쪽에 보이도록 스크롤한다.
     */
    public void moveTo(int offset) {
        int safeOffset = Math.max(0, Math.min(offset, textArea.getDocument().getLength()));
        textArea.setCaretPosition(safeOffset);
        SwingUtilities.invokeLater(() -> {
            try {
                Rectangle area = textArea.modelToView2D(safeOffset).getBounds();
                area.height = textArea.getVisibleRect().height;
                area.y = Math.max(0, area.y - textArea.getLineHeight() * 3);
                textArea.scrollRectToVisible(area);
            } catch (BadLocationException ignored) {
                // 위치를 문서 길이 안으로 제한했으므로 발생하지 않는다.
            }
            textArea.requestFocusInWindow();
        });
    }

    public void moveToLine(int line) {
        try {
            moveTo(textArea.getLineStartOffset(Math.max(0, Math.min(line, textArea.getLineCount() - 1))));
        } catch (BadLocationException ignored) {
            // 줄 번호를 범위 안으로 제한했으므로 발생하지 않는다.
        }
    }
}
