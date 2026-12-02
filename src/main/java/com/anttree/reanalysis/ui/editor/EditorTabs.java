package com.anttree.reanalysis.ui.editor;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.ui.Dialogs;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import java.awt.CardLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/**
 * 편집기 탭 묶음. 탭이 없을 때는 사용 안내를 보여준다.
 */
public final class EditorTabs extends JPanel {

    private static final String EMPTY = "empty";
    private static final String TABS = "tabs";

    private final JTabbedPane tabbedPane = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
    private final Map<String, EditorTab> tabs = new LinkedHashMap<>();
    private final CardLayout cards = new CardLayout();

    public EditorTabs() {
        setLayout(cards);
        tabbedPane.putClientProperty("JTabbedPane.tabClosable", true);
        tabbedPane.putClientProperty("JTabbedPane.tabCloseToolTipText", Messages.get("editortabs.close"));
        tabbedPane.putClientProperty("JTabbedPane.tabCloseCallback", (BiConsumer<JTabbedPane, Integer>) (pane, index) -> close(index));
        add(welcome(), EMPTY);
        add(tabbedPane, TABS);
        cards.show(this, EMPTY);
    }

    public void open(EditorTab tab) {
        EditorTab existing = tabs.get(tab.key());
        if (existing != null) {
            tabbedPane.setSelectedComponent(existing.component());
            return;
        }
        tabs.put(tab.key(), tab);
        tabbedPane.addTab(tab.title(), tab.icon(), tab.component(), tab.tooltip());
        tab.onTitleChanged(() -> refreshTitle(tab));
        tabbedPane.setSelectedComponent(tab.component());
        cards.show(this, TABS);
    }

    public Optional<EditorTab> find(String key) {
        return Optional.ofNullable(tabs.get(key));
    }

    public void select(EditorTab tab) {
        tabbedPane.setSelectedComponent(tab.component());
    }

    public Optional<EditorTab> current() {
        int index = tabbedPane.getSelectedIndex();
        if (index < 0) {
            return Optional.empty();
        }
        return tabs.values().stream().filter(tab -> tab.component() == tabbedPane.getComponentAt(index)).findFirst();
    }

    public List<PatchEditorTab> patchTabs() {
        return tabs.values().stream()
                .filter(tab -> tab instanceof PatchEditorTab)
                .map(tab -> (PatchEditorTab) tab)
                .collect(Collectors.toList());
    }

    public void saveAll() {
        for (EditorTab tab : tabs.values()) {
            tab.save();
        }
    }

    public boolean hasUnsavedChanges() {
        return tabs.values().stream().anyMatch(EditorTab::isDirty);
    }

    public void closeAll() {
        tabs.clear();
        tabbedPane.removeAll();
        cards.show(this, EMPTY);
    }

    public void closeByKey(String key) {
        EditorTab tab = tabs.remove(key);
        if (tab != null) {
            tabbedPane.remove(tab.component());
        }
        if (tabs.isEmpty()) {
            cards.show(this, EMPTY);
        }
    }

    private void close(int index) {
        EditorTab tab = new ArrayList<>(tabs.values()).stream()
                .filter(candidate -> candidate.component() == tabbedPane.getComponentAt(index))
                .findFirst()
                .orElse(null);
        if (tab == null) {
            return;
        }
        if (tab.isDirty() && Dialogs.confirm(this, Messages.get("editortabs.confirm.save", tab.title().replace("* ", "")))) {
            tab.save();
        }
        closeByKey(tab.key());
    }

    public void refreshTitles() {
        tabs.values().forEach(this::refreshTitle);
    }

    private void refreshTitle(EditorTab tab) {
        int index = tabbedPane.indexOfComponent(tab.component());
        if (index >= 0) {
            tabbedPane.setTitleAt(index, tab.title());
            tabbedPane.setToolTipTextAt(index, tab.tooltip());
        }
    }

    private static JPanel welcome() {
        JPanel panel = new JPanel(new java.awt.BorderLayout());
        JLabel label = new JLabel(Messages.get("editortabs.welcome"), SwingConstants.CENTER);
        panel.add(label, java.awt.BorderLayout.CENTER);
        return panel;
    }
}
