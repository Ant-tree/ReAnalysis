package com.anttree.reanalysis.ui.editor;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.reverse.DecompiledSource;
import com.anttree.reanalysis.ui.tree.GlyphIcon;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * jadx 디컴파일 결과를 보여주는 읽기 전용 탭.
 * Ctrl(맥은 Cmd)+클릭 또는 F3으로 선언 위치로 이동하고, 우클릭 메뉴로 패치를 만든다.
 */
public final class DecompiledCodeTab implements EditorTab {

    private final DecompiledSource source;
    private final CodeEditorPanel editor = new CodeEditorPanel(SyntaxConstants.SYNTAX_STYLE_JAVA, false);
    private final CodeNavigator navigator;

    public DecompiledCodeTab(DecompiledSource source, CodeNavigator navigator) {
        this.source = source;
        this.navigator = navigator;
        editor.setText(source.code());
        RSyntaxTextArea textArea = editor.textArea();
        textArea.addMouseListener(new NavigationClick());
        textArea.registerKeyboardAction(
                event -> navigator.navigateToDeclaration(source, textArea.getCaretPosition()),
                KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0),
                JComponent.WHEN_FOCUSED
        );
        extendPopupMenu(textArea.getPopupMenu());
    }

    public static String keyOf(DecompiledSource source) {
        return "code:" + source.ownerName();
    }

    public void moveTo(int offset) {
        editor.moveTo(offset);
    }

    @Override
    public String key() {
        return keyOf(source);
    }

    @Override
    public String title() {
        String name = source.ownerName();
        return name.substring(name.lastIndexOf('.') + 1);
    }

    @Override
    public String tooltip() {
        return source.ownerName() + " (" + source.requested().dexName() + ")";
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

    private void extendPopupMenu(JPopupMenu menu) {
        RSyntaxTextArea textArea = editor.textArea();
        menu.insert(new JPopupMenu.Separator(), 0);
        menu.insert(menuItem(Messages.get("decompiledtab.menu.createpatch"), () -> navigator.createPatchFor(source)), 0);
        menu.insert(menuItem(Messages.get("decompiledtab.menu.replaceenclosing"), () -> navigator.replaceEnclosingMember(source, textArea.getCaretPosition())), 0);
        menu.insert(menuItem(Messages.get("decompiledtab.menu.gotodeclaration"), () -> navigator.navigateToDeclaration(source, textArea.getCaretPosition())), 0);
    }

    private static JMenuItem menuItem(String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(event -> action.run());
        return item;
    }

    private final class NavigationClick extends MouseAdapter {

        @Override
        public void mouseClicked(MouseEvent event) {
            int shortcut = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
            if ((event.getModifiersEx() & shortcut) == 0 || event.getButton() != MouseEvent.BUTTON1) {
                return;
            }
            Point point = event.getPoint();
            int offset = editor.textArea().viewToModel2D(point);
            navigator.navigateToDeclaration(source, offset);
        }

        @Override
        public void mousePressed(MouseEvent event) {
            if (event.isPopupTrigger()) {
                moveCaret(event);
            }
        }

        private void moveCaret(MouseEvent event) {
            int offset = editor.textArea().viewToModel2D(event.getPoint());
            if (offset >= 0) {
                editor.textArea().setCaretPosition(offset);
            }
        }
    }
}
