package com.anttree.reanalysis.ui.dialog;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ProgressSink;
import com.anttree.reanalysis.reverse.CodeSearcher;
import com.anttree.reanalysis.reverse.Decompiler;
import com.anttree.reanalysis.reverse.SearchHit;
import com.anttree.reanalysis.reverse.SearchQuery;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;

/**
 * 클래스 이름, 멤버 이름, 디컴파일 코드 전체에서 문자열을 찾는 창.
 * 코드 검색은 모든 클래스를 디컴파일하므로 시간이 걸리며, 중간에 멈출 수 있다.
 */
public final class SearchDialog extends JDialog {

    private final Decompiler decompiler;
    private final Consumer<SearchHit> opener;
    private final JTextField queryField = new JTextField(30);
    private final JCheckBox classScope = new JCheckBox(SearchQuery.Scope.CLASS_NAME.label(), true);
    private final JCheckBox memberScope = new JCheckBox(SearchQuery.Scope.MEMBER_NAME.label(), true);
    private final JCheckBox codeScope = new JCheckBox(SearchQuery.Scope.CODE.label(), false);
    private final JCheckBox caseSensitive = new JCheckBox(Messages.get("search.casesensitive"));
    private final JButton searchButton = new JButton(Messages.get("search.search"));
    private final JButton stopButton = new JButton(Messages.get("search.stop"));
    private final DefaultListModel<HitItem> results = new DefaultListModel<>();
    private final JList<HitItem> resultList = new JList<>(results);
    private final JLabel status = new JLabel(" ");
    private final JProgressBar progress = new JProgressBar();
    private SearchWorker worker;

    public SearchDialog(Window owner, Decompiler decompiler, Consumer<SearchHit> opener) {
        super(owner, Messages.get("search.title"), ModalityType.MODELESS);
        this.decompiler = decompiler;
        this.opener = opener;
        queryField.putClientProperty("JTextField.placeholderText", Messages.get("search.query.placeholder"));
        queryField.addActionListener(event -> startSearch());
        searchButton.addActionListener(event -> startSearch());
        stopButton.addActionListener(event -> stopSearch());
        stopButton.setEnabled(false);
        resultList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && resultList.getSelectedValue() != null) {
                    opener.accept(resultList.getSelectedValue().hit);
                }
            }
        });
        resultList.registerKeyboardAction(
                event -> {
                    if (resultList.getSelectedValue() != null) {
                        opener.accept(resultList.getSelectedValue().hit);
                    }
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0),
                JComponent.WHEN_FOCUSED
        );
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel top = new JPanel(new BorderLayout(6, 4));
        top.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        JPanel queryRow = new JPanel(new BorderLayout(6, 0));
        queryRow.add(queryField, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        buttons.add(searchButton);
        buttons.add(stopButton);
        queryRow.add(buttons, BorderLayout.EAST);
        JPanel options = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        options.add(classScope);
        options.add(memberScope);
        options.add(codeScope);
        options.add(caseSensitive);
        top.add(queryRow, BorderLayout.NORTH);
        top.add(options, BorderLayout.SOUTH);

        JPanel bottom = new JPanel(new BorderLayout(6, 0));
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 8, 6, 8));
        progress.setVisible(false);
        bottom.add(status, BorderLayout.CENTER);
        bottom.add(progress, BorderLayout.EAST);

        getContentPane().add(top, BorderLayout.NORTH);
        getContentPane().add(new JScrollPane(resultList), BorderLayout.CENTER);
        getContentPane().add(bottom, BorderLayout.SOUTH);
        setSize(new Dimension(820, 520));
        setLocationRelativeTo(owner);
    }

    public void focusQuery(String initial) {
        if (initial != null && !initial.isBlank()) {
            queryField.setText(initial);
        }
        queryField.requestFocusInWindow();
        queryField.selectAll();
    }

    @Override
    public void dispose() {
        stopSearch();
        super.dispose();
    }

    private void startSearch() {
        stopSearch();
        EnumSet<SearchQuery.Scope> scopes = EnumSet.noneOf(SearchQuery.Scope.class);
        if (classScope.isSelected()) {
            scopes.add(SearchQuery.Scope.CLASS_NAME);
        }
        if (memberScope.isSelected()) {
            scopes.add(SearchQuery.Scope.MEMBER_NAME);
        }
        if (codeScope.isSelected()) {
            scopes.add(SearchQuery.Scope.CODE);
        }
        SearchQuery query = new SearchQuery(queryField.getText(), caseSensitive.isSelected(), scopes);
        if (query.isBlank()) {
            return;
        }
        results.clear();
        status.setText(Messages.get("search.status.searching"));
        progress.setIndeterminate(true);
        progress.setVisible(true);
        searchButton.setEnabled(false);
        stopButton.setEnabled(true);
        worker = new SearchWorker(query);
        worker.execute();
    }

    private void stopSearch() {
        if (worker != null) {
            worker.cancel(true);
            worker = null;
        }
    }

    private void finished(String message) {
        status.setText(message);
        progress.setVisible(false);
        searchButton.setEnabled(true);
        stopButton.setEnabled(false);
    }

    private static final class HitItem {

        private final SearchHit hit;

        private HitItem(SearchHit hit) {
            this.hit = hit;
        }

        @Override
        public String toString() {
            return "[" + hit.scope().label() + "] " + hit.description();
        }
    }

    private final class SearchWorker extends SwingWorker<Void, SearchHit> implements ProgressSink {

        private final SearchQuery query;

        private SearchWorker(SearchQuery query) {
            this.query = query;
        }

        @Override
        protected Void doInBackground() {
            new CodeSearcher(decompiler).search(query, this::publish, this::isCancelled, this);
            return null;
        }

        @Override
        protected void process(List<SearchHit> hits) {
            if (isCancelled()) {
                return;
            }
            hits.forEach(hit -> results.addElement(new HitItem(hit)));
            status.setText(Messages.get("search.status.results", results.size()));
        }

        @Override
        protected void done() {
            finished(isCancelled()
                    ? Messages.get("search.status.resultsstopped", results.size())
                    : Messages.get("search.status.results", results.size()));
        }

        @Override
        public void step(String message) {
        }

        @Override
        public void progress(int done, int total) {
            javax.swing.SwingUtilities.invokeLater(() -> {
                progress.setIndeterminate(false);
                progress.setMaximum(total);
                progress.setValue(done);
            });
        }
    }
}
