package com.anttree.reanalysis.ui.tree;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.reverse.ClassCatalog;
import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.reverse.MemberEntry;

import javax.swing.BorderFactory;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * dex -> 패키지 -> 클래스 -> (내부 클래스, 멤버) 구조의 트리. 상단 입력란으로 클래스 이름을 거른다.
 */
public final class ClassTreePanel extends JPanel {

    private static final int AUTO_EXPAND_LIMIT = 400;

    private final ClassTreeListener listener;
    private final JTextField filterField = new JTextField();
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode("root");
    private final DefaultTreeModel model = new DefaultTreeModel(root);
    private final JTree tree = new JTree(model);
    private final Timer filterTimer;
    private ClassCatalog catalog;

    public ClassTreePanel(ClassTreeListener listener) {
        super(new BorderLayout());
        this.listener = listener;
        filterField.putClientProperty("JTextField.placeholderText", Messages.get("classtree.filter.placeholder"));
        filterField.putClientProperty("JTextField.showClearButton", true);
        filterField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(4, 4, 4, 4),
                filterField.getBorder()
        ));
        filterTimer = new Timer(300, event -> rebuild());
        filterTimer.setRepeats(false);
        filterField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filterTimer.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filterTimer.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filterTimer.restart();
            }
        });
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setCellRenderer(new Renderer());
        tree.addTreeWillExpandListener(new LazyMembers());
        tree.addMouseListener(new Mouse());
        add(filterField, BorderLayout.NORTH);
        add(new JScrollPane(tree), BorderLayout.CENTER);
    }

    public void show(ClassCatalog catalog) {
        this.catalog = catalog;
        filterField.setText("");
        rebuild();
    }

    public void clear() {
        this.catalog = null;
        root.removeAllChildren();
        model.reload();
    }

    public void focusFilter() {
        filterField.requestFocusInWindow();
        filterField.selectAll();
    }

    private void rebuild() {
        root.removeAllChildren();
        if (catalog == null) {
            model.reload();
            return;
        }
        String filter = filterField.getText().trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (String dexName : catalog.dexNames()) {
            List<ClassEntry> classes = matchingTopLevel(catalog.classesIn(dexName), filter);
            if (classes.isEmpty()) {
                continue;
            }
            shown += classes.size();
            root.add(dexNode(dexName, classes));
        }
        model.reload();
        expandAfterRebuild(!filter.isEmpty() && shown <= AUTO_EXPAND_LIMIT);
    }

    private List<ClassEntry> matchingTopLevel(List<ClassEntry> classes, String filter) {
        Map<String, ClassEntry> topLevel = new LinkedHashMap<>();
        for (ClassEntry entry : classes) {
            if (!filter.isEmpty() && !entry.rawName().toLowerCase(Locale.ROOT).contains(filter)) {
                continue;
            }
            ClassEntry outer = outermost(entry);
            topLevel.putIfAbsent(outer.internalName(), outer);
        }
        return new ArrayList<>(topLevel.values());
    }

    private ClassEntry outermost(ClassEntry entry) {
        ClassEntry current = entry;
        while (current.isInner()) {
            int dollar = current.internalName().lastIndexOf('$');
            if (dollar < 0) {
                return current;
            }
            ClassEntry outer = catalog.find(current.internalName().substring(0, dollar)).orElse(null);
            if (outer == null) {
                return current;
            }
            current = outer;
        }
        return current;
    }

    private DefaultMutableTreeNode dexNode(String dexName, List<ClassEntry> classes) {
        DefaultMutableTreeNode dexNode = new DefaultMutableTreeNode(new TreeItems.DexItem(dexName, classes.size()));
        Map<String, List<ClassEntry>> byPackage = new TreeMap<>();
        for (ClassEntry entry : classes) {
            byPackage.computeIfAbsent(entry.packageName(), name -> new ArrayList<>()).add(entry);
        }
        for (Map.Entry<String, List<ClassEntry>> group : byPackage.entrySet()) {
            DefaultMutableTreeNode packageNode = new DefaultMutableTreeNode(new TreeItems.PackageItem(group.getKey()));
            group.getValue().sort(Comparator.comparing(ClassEntry::simpleName));
            for (ClassEntry entry : group.getValue()) {
                packageNode.add(classNode(entry));
            }
            dexNode.add(packageNode);
        }
        return dexNode;
    }

    private static DefaultMutableTreeNode classNode(ClassEntry entry) {
        DefaultMutableTreeNode node = new DefaultMutableTreeNode(entry);
        node.add(new DefaultMutableTreeNode(new TreeItems.Placeholder()));
        return node;
    }

    private void loadChildren(DefaultMutableTreeNode node, ClassEntry entry) {
        node.removeAllChildren();
        String innerPrefix = entry.internalName() + "$";
        for (ClassEntry candidate : catalog.classesIn(entry.dexName())) {
            String rest = candidate.internalName().startsWith(innerPrefix)
                    ? candidate.internalName().substring(innerPrefix.length())
                    : null;
            if (rest != null && !rest.contains("$")) {
                node.add(classNode(candidate));
            }
        }
        List<MemberEntry> members = entry.members();
        members.sort(Comparator.comparing((MemberEntry member) -> member.isMethod() ? 1 : 0).thenComparing(MemberEntry::name));
        for (MemberEntry member : members) {
            node.add(new DefaultMutableTreeNode(member, false));
        }
        model.nodeStructureChanged(node);
    }

    private void expandAfterRebuild(boolean expandAll) {
        for (int row = 0; row < tree.getRowCount(); row++) {
            TreePath path = tree.getPathForRow(row);
            Object item = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
            boolean expand = item instanceof TreeItems.DexItem || (expandAll && item instanceof TreeItems.PackageItem);
            if (expand) {
                tree.expandRow(row);
            }
        }
    }

    private Object itemAt(MouseEvent event) {
        TreePath path = tree.getPathForLocation(event.getX(), event.getY());
        if (path == null) {
            return null;
        }
        tree.setSelectionPath(path);
        return ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
    }

    private JPopupMenu menuFor(Object item) {
        JPopupMenu menu = new JPopupMenu();
        if (item instanceof ClassEntry) {
            ClassEntry entry = (ClassEntry) item;
            menu.add(menuItem(Messages.get("classtree.menu.decompiled"), () -> listener.openClass(entry)));
            menu.add(menuItem(Messages.get("classtree.menu.smali"), () -> listener.openSmali(entry)));
            menu.addSeparator();
            menu.add(menuItem(Messages.get("classtree.menu.createpatch"), () -> listener.createPatch(entry)));
            menu.addSeparator();
            menu.add(menuItem(Messages.get("classtree.menu.copyclassname"), () -> copy(entry.rawName())));
        } else if (item instanceof MemberEntry) {
            MemberEntry member = (MemberEntry) item;
            menu.add(menuItem(Messages.get("classtree.menu.gotodeclaration"), () -> listener.openMember(member)));
            menu.add(menuItem(member.isMethod() ? Messages.get("classtree.menu.replacemethod") : Messages.get("classtree.menu.replacefield"), () -> listener.replaceMember(member)));
            menu.addSeparator();
            menu.add(menuItem(Messages.get("classtree.menu.copysignature"), () -> copy(member.owner().rawName() + "." + member.shortId())));
        }
        return menu;
    }

    private static JMenuItem menuItem(String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(event -> action.run());
        return item;
    }

    private static void copy(String text) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
    }

    private final class LazyMembers implements TreeWillExpandListener {

        @Override
        public void treeWillExpand(TreeExpansionEvent event) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) event.getPath().getLastPathComponent();
            boolean placeholder = node.getChildCount() == 1
                    && ((DefaultMutableTreeNode) node.getFirstChild()).getUserObject() instanceof TreeItems.Placeholder;
            if (placeholder && node.getUserObject() instanceof ClassEntry) {
                loadChildren(node, (ClassEntry) node.getUserObject());
            }
        }

        @Override
        public void treeWillCollapse(TreeExpansionEvent event) {
        }
    }

    private final class Mouse extends MouseAdapter {

        @Override
        public void mouseClicked(MouseEvent event) {
            if (event.getClickCount() != 2 || event.isPopupTrigger()) {
                return;
            }
            Object item = itemAt(event);
            if (item instanceof ClassEntry) {
                listener.openClass((ClassEntry) item);
            } else if (item instanceof MemberEntry) {
                listener.openMember((MemberEntry) item);
            }
        }

        @Override
        public void mousePressed(MouseEvent event) {
            showPopup(event);
        }

        @Override
        public void mouseReleased(MouseEvent event) {
            showPopup(event);
        }

        private void showPopup(MouseEvent event) {
            if (!event.isPopupTrigger()) {
                return;
            }
            Object item = itemAt(event);
            if (item instanceof ClassEntry || item instanceof MemberEntry) {
                menuFor(item).show(tree, event.getX(), event.getY());
            }
        }
    }

    private static final class Renderer extends DefaultTreeCellRenderer {

        @Override
        public Component getTreeCellRendererComponent(
                JTree tree,
                Object value,
                boolean selected,
                boolean expanded,
                boolean leaf,
                int row,
                boolean hasFocus
        ) {
            super.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);
            Object item = ((DefaultMutableTreeNode) value).getUserObject();
            if (item instanceof TreeItems.DexItem) {
                setIcon(GlyphIcon.DEX);
            } else if (item instanceof TreeItems.PackageItem) {
                setIcon(GlyphIcon.PACKAGE);
            } else if (item instanceof ClassEntry) {
                ClassEntry entry = (ClassEntry) item;
                setIcon(entry.isInterface() ? GlyphIcon.INTERFACE : GlyphIcon.CLASS);
                setText(entry.simpleName());
            } else if (item instanceof MemberEntry) {
                MemberEntry member = (MemberEntry) item;
                setIcon(member.isMethod() ? GlyphIcon.METHOD : GlyphIcon.FIELD);
                setText(member.displayText());
            } else {
                setIcon(null);
            }
            return this;
        }
    }
}
