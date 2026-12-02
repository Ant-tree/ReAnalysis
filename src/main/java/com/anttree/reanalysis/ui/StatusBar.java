package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ProgressSink;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Dimension;

/**
 * 창 아래쪽의 상태 표시줄. 작업 진행 상황을 보여주며 어느 스레드에서 호출해도 된다.
 */
public final class StatusBar extends JPanel implements ProgressSink {

    private final JLabel message = new JLabel(Messages.get("statusbar.initial"));
    private final JLabel detail = new JLabel();
    private final JProgressBar progressBar = new JProgressBar();

    public StatusBar() {
        super(new BorderLayout(8, 0));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIManager.getColor("Component.borderColor")),
                BorderFactory.createEmptyBorder(3, 8, 3, 8)
        ));
        progressBar.setPreferredSize(new Dimension(180, 14));
        progressBar.setVisible(false);
        add(message, BorderLayout.WEST);
        add(detail, BorderLayout.CENTER);
        add(progressBar, BorderLayout.EAST);
    }

    public void showDetail(String text) {
        SwingUtilities.invokeLater(() -> detail.setText(text));
    }

    public void begin(String title) {
        SwingUtilities.invokeLater(() -> {
            message.setText(title);
            progressBar.setIndeterminate(true);
            progressBar.setVisible(true);
        });
    }

    public void end(String text) {
        SwingUtilities.invokeLater(() -> {
            message.setText(text);
            progressBar.setIndeterminate(false);
            progressBar.setVisible(false);
        });
    }

    @Override
    public void step(String text) {
        SwingUtilities.invokeLater(() -> {
            message.setText(text);
            progressBar.setIndeterminate(true);
        });
    }

    @Override
    public void progress(int done, int total) {
        SwingUtilities.invokeLater(() -> {
            progressBar.setIndeterminate(false);
            progressBar.setMaximum(Math.max(1, total));
            progressBar.setValue(done);
        });
    }
}
