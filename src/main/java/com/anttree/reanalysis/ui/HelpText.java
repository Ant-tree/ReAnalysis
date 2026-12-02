package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.common.Messages;

import javax.swing.JEditorPane;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import java.awt.Component;
import java.awt.Dimension;

/**
 * 사용법 안내.
 */
final class HelpText {

    private HelpText() {
    }

    static void show(Component owner) {
        JEditorPane pane = new JEditorPane("text/html", Messages.get("helptext.html"));
        pane.setEditable(false);
        pane.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(pane);
        scroll.setPreferredSize(new Dimension(720, 520));
        JOptionPane.showMessageDialog(owner, scroll, Messages.get("helptext.title"), JOptionPane.PLAIN_MESSAGE);
    }
}
