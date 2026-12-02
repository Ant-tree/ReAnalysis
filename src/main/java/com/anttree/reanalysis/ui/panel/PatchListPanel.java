package com.anttree.reanalysis.ui.panel;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.patch.PatchRepository;
import com.anttree.reanalysis.patch.PatchSource;
import com.anttree.reanalysis.ui.tree.GlyphIcon;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/**
 * 작업 공간의 패치 목록. 체크 상자로 빌드에 포함할지 정하고, 두 번 눌러 연다.
 */
public final class PatchListPanel extends JPanel {

    public interface Actions {

        void openPatch(PatchSource source);

        void deletePatch(PatchSource source);

        void createStandaloneClass();

        void patchStateChanged();
    }

    private static final int CHECKBOX_WIDTH = 24;

    private final DefaultListModel<PatchSource> model = new DefaultListModel<>();
    private final JList<PatchSource> list = new JList<>(model);
    private final Actions actions;
    private PatchRepository repository;

    public PatchListPanel(Actions actions) {
        super(new BorderLayout());
        this.actions = actions;
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 4));
        header.add(new JLabel(Messages.get("patchlist.title")), BorderLayout.WEST);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        buttons.add(toolButton(Messages.get("patchlist.newclass"), Messages.get("patchlist.newclass.tooltip"), actions::createStandaloneClass));
        buttons.add(toolButton(Messages.get("patchlist.open"), Messages.get("patchlist.open.tooltip"), () -> withSelection(actions::openPatch)));
        buttons.add(toolButton(Messages.get("patchlist.delete"), Messages.get("patchlist.delete.tooltip"), () -> withSelection(actions::deletePatch)));
        header.add(buttons, BorderLayout.EAST);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new Renderer());
        list.addMouseListener(new Clicks());
        add(header, BorderLayout.NORTH);
        add(new JScrollPane(list), BorderLayout.CENTER);
    }

    public void show(PatchRepository repository) {
        this.repository = repository;
        refresh();
    }

    public void clear() {
        this.repository = null;
        model.clear();
    }

    public void refresh() {
        model.clear();
        if (repository != null) {
            repository.all().forEach(model::addElement);
        }
    }

    private void withSelection(Consumer<PatchSource> action) {
        PatchSource selected = list.getSelectedValue();
        if (selected != null) {
            action.accept(selected);
        }
    }

    private static JButton toolButton(String text, String tooltip, Runnable action) {
        JButton button = new JButton(text);
        button.setToolTipText(tooltip);
        button.putClientProperty("JButton.buttonType", "toolBarButton");
        button.addActionListener(event -> action.run());
        return button;
    }

    private final class Clicks extends MouseAdapter {

        @Override
        public void mouseClicked(MouseEvent event) {
            int index = list.locationToIndex(event.getPoint());
            if (index < 0 || !list.getCellBounds(index, index).contains(event.getPoint())) {
                return;
            }
            PatchSource source = model.get(index);
            if (event.getX() - list.getCellBounds(index, index).x < CHECKBOX_WIDTH) {
                source.changeEnabled(!source.isEnabled());
                repository.save(source);
                list.repaint();
                actions.patchStateChanged();
                return;
            }
            if (event.getClickCount() == 2) {
                actions.openPatch(source);
            }
        }
    }

    private static final class Renderer extends JPanel implements ListCellRenderer<PatchSource> {

        private final JCheckBox checkBox = new JCheckBox();
        private final JLabel label = new JLabel();

        private Renderer() {
            super(new BorderLayout(4, 0));
            setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 4));
            checkBox.setOpaque(false);
            add(checkBox, BorderLayout.WEST);
            add(label, BorderLayout.CENTER);
            label.setIcon(GlyphIcon.PATCH);
        }

        @Override
        public Component getListCellRendererComponent(
                JList<? extends PatchSource> list,
                PatchSource value,
                int index,
                boolean selected,
                boolean focused
        ) {
            checkBox.setSelected(value.isEnabled());
            label.setText(value.simpleName());
            label.setToolTipText(value.className());
            setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            label.setForeground(selected ? list.getSelectionForeground() : list.getForeground());
            label.setEnabled(value.isEnabled());
            return this;
        }
    }
}
