package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.common.Messages;

import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.Component;
import java.awt.Dimension;

/**
 * 자주 쓰는 메시지 대화 상자.
 */
public final class Dialogs {

    private static final int LONG_MESSAGE = 300;

    private Dialogs() {
    }

    public static void error(Component owner, String message) {
        JOptionPane.showMessageDialog(owner, content(message), Messages.get("dialogs.title.error"), JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component owner, String message) {
        JOptionPane.showMessageDialog(owner, content(message), Messages.get("dialogs.title.info"), JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component owner, String message) {
        return JOptionPane.showConfirmDialog(owner, content(message), Messages.get("dialogs.title.confirm"), JOptionPane.OK_CANCEL_OPTION)
                == JOptionPane.OK_OPTION;
    }

    public static String input(Component owner, String message, String initial) {
        Object value = JOptionPane.showInputDialog(owner, message, Messages.get("dialogs.title.input"), JOptionPane.PLAIN_MESSAGE, null, null, initial);
        return value == null ? null : value.toString().trim();
    }

    /**
     * 긴 메시지는 스크롤 가능한 텍스트 영역으로 보여준다.
     */
    private static Object content(String message) {
        if (message == null || message.length() < LONG_MESSAGE) {
            return message;
        }
        JTextArea area = new JTextArea(message);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(560, 260));
        return scroll;
    }
}
