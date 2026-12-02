package com.anttree.reanalysis.ui.panel;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.ui.Themes;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;

/**
 * 작업 로그. 오류는 빨간색, 경고는 노란색, 성공은 초록색으로 표시한다.
 */
public final class LogPanel extends JPanel implements AppLog.Listener {

    private static final int MAX_CHARACTERS = 2_000_000;

    private final JTextPane textPane = new JTextPane();

    public LogPanel() {
        super(new BorderLayout());
        textPane.setEditable(false);
        textPane.setFont(Themes.codeFont());
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 4));
        header.add(new JLabel(Messages.get("logpanel.title")), BorderLayout.WEST);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        JButton clear = new JButton(Messages.get("logpanel.clear"));
        clear.putClientProperty("JButton.buttonType", "toolBarButton");
        clear.addActionListener(event -> textPane.setText(""));
        buttons.add(clear);
        header.add(buttons, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        add(new JScrollPane(textPane), BorderLayout.CENTER);
        AppLog.addListener(this);
    }

    @Override
    public void onLog(AppLog.Level level, String line) {
        SwingUtilities.invokeLater(() -> append(level, line));
    }

    private void append(AppLog.Level level, String line) {
        StyledDocument document = textPane.getStyledDocument();
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setForeground(style, colorOf(level));
        try {
            if (document.getLength() > MAX_CHARACTERS) {
                document.remove(0, document.getLength() / 2);
            }
            document.insertString(document.getLength(), line + "\n", style);
            textPane.setCaretPosition(document.getLength());
        } catch (BadLocationException ignored) {
            // 문서 끝에 추가하므로 발생하지 않는다.
        }
    }

    private static Color colorOf(AppLog.Level level) {
        switch (level) {
            case ERROR:
                return Themes.ERROR;
            case WARN:
                return Themes.WARNING;
            case SUCCESS:
                return Themes.SUCCESS;
            default:
                return UIManager.getColor("TextPane.foreground");
        }
    }
}
