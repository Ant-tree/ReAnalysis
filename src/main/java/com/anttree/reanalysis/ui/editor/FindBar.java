package com.anttree.reanalysis.ui.editor;

import com.anttree.reanalysis.common.Messages;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.SearchContext;
import org.fife.ui.rtextarea.SearchEngine;
import org.fife.ui.rtextarea.SearchResult;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.UIManager;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;

/**
 * 편집기 아래쪽의 찾기 막대. Enter는 다음, Shift+Enter는 이전, Esc는 닫기이다.
 */
final class FindBar extends JPanel {

    private final RSyntaxTextArea textArea;
    private final JTextField queryField = new JTextField(24);
    private final JCheckBox matchCase = new JCheckBox(Messages.get("findbar.matchcase"));
    private final JCheckBox regex = new JCheckBox(Messages.get("findbar.regex"));
    private final JCheckBox wholeWord = new JCheckBox(Messages.get("findbar.wholeword"));
    private final JLabel status = new JLabel();

    FindBar(RSyntaxTextArea textArea) {
        super(new FlowLayout(FlowLayout.LEFT, 6, 3));
        this.textArea = textArea;
        setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, UIManager.getColor("Component.borderColor")));
        queryField.putClientProperty("JTextField.placeholderText", Messages.get("findbar.query.placeholder"));
        JButton previous = new JButton(Messages.get("findbar.previous"));
        JButton next = new JButton(Messages.get("findbar.next"));
        JButton close = new JButton(Messages.get("findbar.close"));
        previous.addActionListener(event -> find(false));
        next.addActionListener(event -> find(true));
        close.addActionListener(event -> hideBar());
        queryField.addActionListener(event -> find(true));
        queryField.registerKeyboardAction(
                event -> find(false),
                KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK),
                JComponent.WHEN_FOCUSED
        );
        registerKeyboardAction(
                event -> hideBar(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT
        );
        add(new JLabel(Messages.get("findbar.title")));
        add(queryField);
        add(previous);
        add(next);
        add(matchCase);
        add(regex);
        add(wholeWord);
        add(status);
        add(close);
        setVisible(false);
    }

    void showBar() {
        String selected = textArea.getSelectedText();
        if (selected != null && !selected.contains("\n")) {
            queryField.setText(selected);
        }
        setVisible(true);
        queryField.requestFocusInWindow();
        queryField.selectAll();
    }

    void hideBar() {
        SearchEngine.markAll(textArea, new SearchContext());
        setVisible(false);
        textArea.requestFocusInWindow();
    }

    private void find(boolean forward) {
        String query = queryField.getText();
        if (query.isEmpty()) {
            return;
        }
        SearchContext context = new SearchContext(query);
        context.setMatchCase(matchCase.isSelected());
        context.setRegularExpression(regex.isSelected());
        context.setWholeWord(wholeWord.isSelected());
        context.setSearchForward(forward);
        context.setSearchWrap(true);
        context.setMarkAll(true);
        SearchResult result = SearchEngine.find(textArea, context);
        status.setText(result.wasFound() ? Messages.get("findbar.status.count", result.getMarkedCount()) : Messages.get("findbar.status.notfound"));
    }
}
