package com.anttree.reanalysis.ui.dialog;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.reverse.MemberEntry;

import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 패치를 만들 때 교체할 메서드와 필드를 고른다.
 */
public final class MemberPickerDialog {

    public Optional<List<MemberEntry>> show(Component owner, ClassEntry target) {
        List<MemberEntry> members = target.members().stream()
                .filter(member -> !member.isConstructor() && !member.isSynthetic())
                .collect(Collectors.toList());
        MemberTableModel model = new MemberTableModel(members);
        JTable table = new JTable(model);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        table.getColumnModel().getColumn(1).setMaxWidth(60);
        table.setFillsViewportHeight(true);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(620, 320));
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.add(new Form().note(Messages.get("memberpicker.note", target.rawName(), target.dexName())), BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        int answer = JOptionPane.showConfirmDialog(owner, panel, Messages.get("memberpicker.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return Optional.empty();
        }
        return Optional.of(model.selected());
    }

    private static final class MemberTableModel extends AbstractTableModel {

        private static final String[] COLUMNS = {"memberpicker.column.replace", "memberpicker.column.kind", "memberpicker.column.member"};

        private final List<MemberEntry> members;
        private final boolean[] checked;

        private MemberTableModel(List<MemberEntry> members) {
            this.members = members;
            this.checked = new boolean[members.size()];
        }

        private List<MemberEntry> selected() {
            List<MemberEntry> selected = new ArrayList<>();
            for (int i = 0; i < members.size(); i++) {
                if (checked[i]) {
                    selected.add(members.get(i));
                }
            }
            return selected;
        }

        @Override
        public int getRowCount() {
            return members.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return Messages.get(COLUMNS[column]);
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return column == 0;
        }

        @Override
        public Object getValueAt(int row, int column) {
            MemberEntry member = members.get(row);
            if (column == 0) {
                return checked[row];
            }
            if (column == 1) {
                return member.isMethod() ? Messages.get("memberpicker.kind.method") : Messages.get("memberpicker.kind.field");
            }
            return member.displayText();
        }

        @Override
        public void setValueAt(Object value, int row, int column) {
            checked[row] = Boolean.TRUE.equals(value);
            fireTableCellUpdated(row, column);
        }
    }
}
