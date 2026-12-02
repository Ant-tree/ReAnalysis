package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.app.AppContext;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.patch.PatchSource;
import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.reverse.DecompiledSource;
import com.anttree.reanalysis.reverse.MemberEntry;
import com.anttree.reanalysis.session.AnalysisSession;
import com.anttree.reanalysis.settings.AppSettings;
import com.anttree.reanalysis.sign.SigningProfile;
import com.anttree.reanalysis.ui.dialog.SearchDialog;
import com.anttree.reanalysis.ui.dialog.SettingsDialog;
import com.anttree.reanalysis.ui.dialog.SigningManagerDialog;
import com.anttree.reanalysis.ui.editor.CodeNavigator;
import com.anttree.reanalysis.ui.editor.EditorTab;
import com.anttree.reanalysis.ui.editor.EditorTabs;
import com.anttree.reanalysis.ui.panel.LogPanel;
import com.anttree.reanalysis.ui.panel.PatchListPanel;
import com.anttree.reanalysis.ui.tree.ClassTreeListener;
import com.anttree.reanalysis.ui.tree.ClassTreePanel;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * ReAnalysis 메인 창. 위쪽에 툴바, 왼쪽에 클래스 트리와 패치 목록, 오른쪽에 편집기 탭과 로그, 아래쪽에 상태 표시줄을 둔다.
 */
public final class MainFrame extends JFrame implements ClassTreeListener, CodeNavigator, PatchListPanel.Actions {

    private static final String TITLE = "ReAnalysis";
    private static final int SHORTCUT = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();

    private final AppContext context;
    private final Workbench workbench;
    private final NavigationFlow navigation;
    private final PatchFlow patchFlow;
    private final InstallFlow installFlow;
    private final ClassTreePanel classTree;
    private final PatchListPanel patchList;
    private final JComboBox<SigningItem> signingCombo = new JComboBox<>();
    private SearchDialog searchDialog;

    public MainFrame(AppContext context) {
        super(TITLE);
        this.context = context;
        StatusBar statusBar = new StatusBar();
        EditorTabs editors = new EditorTabs();
        this.workbench = new Workbench(context, this, new TaskRunner(this, statusBar), editors, statusBar);
        this.classTree = new ClassTreePanel(this);
        this.patchList = new PatchListPanel(this);
        workbench.attachPanels(classTree, patchList);
        this.patchFlow = new PatchFlow(workbench);
        this.navigation = new NavigationFlow(workbench, this);
        this.installFlow = new InstallFlow(workbench, patchFlow);

        setJMenuBar(menuBar());
        getContentPane().add(toolBar(), BorderLayout.NORTH);
        getContentPane().add(body(editors), BorderLayout.CENTER);
        getContentPane().add(statusBar, BorderLayout.SOUTH);
        setTransferHandler(new PackageDropHandler());
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                exit();
            }
        });
        setSize(new Dimension(1440, 900));
        setLocationRelativeTo(null);
        refreshSigningCombo();
    }

    public void openPackage(Path file) {
        if (workbench.editors().hasUnsavedChanges() && Dialogs.confirm(this, Messages.get("mainframe.confirm.saveunsaved"))) {
            workbench.editors().saveAll();
        }
        if (file.getParent() != null) {
            context.settings().changeLastOpenDirectory(file.getParent().toString());
            context.saveSettings();
        }
        workbench.tasks().run(Messages.get("mainframe.task.open", file.getFileName()), progress -> AnalysisSession.open(file, context.workspacesRoot(), progress), session -> {
            workbench.replaceSession(session);
            workbench.editors().closeAll();
            closeSearchDialog();
            classTree.show(session.decompiler().catalog());
            patchList.show(session.patches());
            setTitle(TITLE + " - " + session.input().path().getFileName());
            workbench.statusBar().showDetail(Messages.get(
                    "mainframe.status.detail",
                    session.manifest().packageName(),
                    session.input().type(),
                    String.valueOf(session.manifest().minSdkVersion()),
                    session.dexFiles().size(),
                    session.decompiler().catalog().size()
            ));
        });
    }

    @Override
    public void openClass(ClassEntry entry) {
        navigation.openClass(entry);
    }

    @Override
    public void openSmali(ClassEntry entry) {
        navigation.openSmali(entry);
    }

    @Override
    public void openMember(MemberEntry member) {
        navigation.openMember(member);
    }

    @Override
    public void createPatch(ClassEntry entry) {
        patchFlow.createPatch(entry);
    }

    @Override
    public void replaceMember(MemberEntry member) {
        patchFlow.replaceMember(member);
    }

    @Override
    public void navigateToDeclaration(DecompiledSource source, int offset) {
        navigation.navigateToDeclaration(source, offset);
    }

    @Override
    public void replaceEnclosingMember(DecompiledSource source, int offset) {
        patchFlow.replaceEnclosingMember(source, offset);
    }

    @Override
    public void createPatchFor(DecompiledSource source) {
        patchFlow.createPatch(source.requested());
    }

    @Override
    public void openPatch(PatchSource source) {
        patchFlow.openPatch(source);
    }

    @Override
    public void deletePatch(PatchSource source) {
        patchFlow.deletePatch(source);
    }

    @Override
    public void createStandaloneClass() {
        patchFlow.createStandaloneClass();
    }

    @Override
    public void patchStateChanged() {
        workbench.editors().refreshTitles();
    }

    private JMenuBar menuBar() {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu(Messages.get("mainframe.menu.file"));
        file.add(menuItem(Messages.get("mainframe.menu.file.open"), KeyStroke.getKeyStroke(KeyEvent.VK_O, SHORTCUT), this::chooseAndOpen));
        file.add(menuItem(Messages.get("mainframe.menu.file.openoutput"), null, () -> openWorkspaceFolder(true)));
        file.add(menuItem(Messages.get("mainframe.menu.file.openworkspace"), null, () -> openWorkspaceFolder(false)));
        file.addSeparator();
        file.add(menuItem(Messages.get("mainframe.menu.file.exit"), null, this::exit));
        bar.add(file);

        JMenu edit = new JMenu(Messages.get("mainframe.menu.edit"));
        edit.add(menuItem(Messages.get("mainframe.menu.edit.save"), KeyStroke.getKeyStroke(KeyEvent.VK_S, SHORTCUT), this::saveCurrent));
        edit.add(menuItem(Messages.get("mainframe.menu.edit.saveall"), KeyStroke.getKeyStroke(KeyEvent.VK_S, SHORTCUT | KeyEvent.SHIFT_DOWN_MASK), () -> workbench.editors().saveAll()));
        edit.addSeparator();
        edit.add(menuItem(Messages.get("mainframe.menu.edit.find"), KeyStroke.getKeyStroke(KeyEvent.VK_F, SHORTCUT), this::findInCurrent));
        edit.add(menuItem(Messages.get("mainframe.menu.edit.search"), KeyStroke.getKeyStroke(KeyEvent.VK_F, SHORTCUT | KeyEvent.SHIFT_DOWN_MASK), this::openSearch));
        edit.add(menuItem(Messages.get("mainframe.menu.edit.classfilter"), KeyStroke.getKeyStroke(KeyEvent.VK_N, SHORTCUT), classTree::focusFilter));
        bar.add(edit);

        JMenu patch = new JMenu(Messages.get("mainframe.menu.patch"));
        patch.add(menuItem(Messages.get("mainframe.menu.patch.newclass"), null, patchFlow::createStandaloneClass));
        patch.addSeparator();
        patch.add(menuItem(Messages.get("mainframe.menu.patch.compilecheck"), KeyStroke.getKeyStroke(KeyEvent.VK_B, SHORTCUT | KeyEvent.SHIFT_DOWN_MASK), patchFlow::compileCheck));
        patch.add(menuItem(Messages.get("mainframe.menu.patch.build"), KeyStroke.getKeyStroke(KeyEvent.VK_B, SHORTCUT), () -> patchFlow.build(null)));
        bar.add(patch);

        JMenu device = new JMenu(Messages.get("mainframe.menu.device"));
        device.add(menuItem(Messages.get("mainframe.menu.device.install"), KeyStroke.getKeyStroke(KeyEvent.VK_I, SHORTCUT | KeyEvent.SHIFT_DOWN_MASK), installFlow::install));
        bar.add(device);

        JMenu tools = new JMenu(Messages.get("mainframe.menu.tools"));
        tools.add(menuItem(Messages.get("mainframe.menu.tools.signing"), null, this::openSigningManager));
        tools.add(menuItem(Messages.get("mainframe.menu.tools.settings"), KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, SHORTCUT), this::openSettings));
        bar.add(tools);

        JMenu help = new JMenu(Messages.get("mainframe.menu.help"));
        help.add(menuItem(Messages.get("mainframe.menu.help.usage"), KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), () -> HelpText.show(this)));
        bar.add(help);
        return bar;
    }

    private JToolBar toolBar() {
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);
        toolBar.add(toolButton(Messages.get("mainframe.toolbar.open"), Messages.get("mainframe.toolbar.open.tooltip"), this::chooseAndOpen));
        toolBar.add(toolButton(Messages.get("mainframe.toolbar.save"), Messages.get("mainframe.toolbar.save.tooltip"), this::saveCurrent));
        toolBar.addSeparator();
        toolBar.add(toolButton(Messages.get("mainframe.toolbar.newclass"), Messages.get("mainframe.toolbar.newclass.tooltip"), patchFlow::createStandaloneClass));
        toolBar.add(toolButton(Messages.get("mainframe.toolbar.compilecheck"), Messages.get("mainframe.toolbar.compilecheck.tooltip"), patchFlow::compileCheck));
        toolBar.add(toolButton(Messages.get("mainframe.toolbar.build"), Messages.get("mainframe.toolbar.build.tooltip"), () -> patchFlow.build(null)));
        toolBar.add(toolButton(Messages.get("mainframe.toolbar.install"), Messages.get("mainframe.toolbar.install.tooltip"), installFlow::install));
        toolBar.addSeparator();
        toolBar.add(toolButton(Messages.get("mainframe.toolbar.search"), Messages.get("mainframe.toolbar.search.tooltip"), this::openSearch));
        toolBar.addSeparator();
        toolBar.add(new JLabel(Messages.get("mainframe.toolbar.signing")));
        signingCombo.setMaximumSize(new Dimension(260, 30));
        signingCombo.setToolTipText(Messages.get("mainframe.toolbar.signing.tooltip"));
        signingCombo.addActionListener(event -> selectSigningProfile());
        toolBar.add(signingCombo);
        toolBar.add(toolButton(Messages.get("mainframe.toolbar.signingmanager"), Messages.get("mainframe.toolbar.signingmanager.tooltip"), this::openSigningManager));
        toolBar.add(Box.createHorizontalGlue());
        toolBar.add(toolButton(Messages.get("mainframe.toolbar.settings"), Messages.get("mainframe.toolbar.settings.tooltip"), this::openSettings));
        return toolBar;
    }

    private JComponent body(EditorTabs editors) {
        JSplitPane left = new JSplitPane(JSplitPane.VERTICAL_SPLIT, classTree, patchList);
        left.setResizeWeight(0.75);
        JSplitPane right = new JSplitPane(JSplitPane.VERTICAL_SPLIT, editors, new LogPanel());
        right.setResizeWeight(0.78);
        JSplitPane main = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        main.setDividerLocation(360);
        SwingUtilities.invokeLater(() -> {
            left.setDividerLocation(0.72);
            right.setDividerLocation(0.76);
        });
        JPanel panel = new JPanel(new BorderLayout());
        panel.add(main, BorderLayout.CENTER);
        return panel;
    }

    private void chooseAndOpen() {
        String lastDirectory = context.settings().lastOpenDirectory();
        JFileChooser chooser = new JFileChooser(lastDirectory == null ? null : new File(lastDirectory));
        chooser.setFileFilter(new FileNameExtensionFilter(Messages.get("mainframe.filter.package"), "apk", "aab"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            openPackage(chooser.getSelectedFile().toPath());
        }
    }

    private void saveCurrent() {
        workbench.editors().current().ifPresent(EditorTab::save);
    }

    private void findInCurrent() {
        workbench.editors().current().ifPresent(EditorTab::showFindBar);
    }

    private void openSearch() {
        workbench.requireSession().ifPresent(session -> {
            if (searchDialog == null || !searchDialog.isDisplayable()) {
                searchDialog = new SearchDialog(this, session.decompiler(), navigation::openSearchHit);
            }
            searchDialog.setVisible(true);
            searchDialog.focusQuery(null);
        });
    }

    private void closeSearchDialog() {
        if (searchDialog != null) {
            searchDialog.dispose();
            searchDialog = null;
        }
    }

    private void openSigningManager() {
        new SigningManagerDialog(this, context.signingProfiles()).setVisible(true);
        refreshSigningCombo();
    }

    private void openSettings() {
        AppSettings.Theme before = context.settings().theme();
        AppSettings.Language languageBefore = context.settings().language();
        if (!new SettingsDialog(context.settings(), context.home().defaultWorkspaceRoot()).show(this)) {
            return;
        }
        context.saveSettings();
        if (before != context.settings().theme()) {
            Themes.apply(context.settings().theme());
            SwingUtilities.updateComponentTreeUI(this);
            Dialogs.info(this, Messages.get("mainframe.info.themetabs"));
        }
        if (languageBefore != context.settings().language()) {
            Dialogs.info(this, Messages.get("mainframe.info.languagerestart"));
        }
    }

    private void openWorkspaceFolder(boolean output) {
        workbench.requireSession().ifPresent(session -> {
            Path folder = output ? session.workspace().outputDirectory() : session.workspace().root();
            try {
                Desktop.getDesktop().open(folder.toFile());
            } catch (IOException | UnsupportedOperationException e) {
                Dialogs.error(this, Messages.get("mainframe.error.openfolder", folder));
            }
        });
    }

    private void refreshSigningCombo() {
        String selectedId = context.settings().selectedSigningProfileId();
        signingCombo.removeAllItems();
        signingCombo.addItem(new SigningItem(null));
        SigningItem selected = null;
        for (SigningProfile profile : context.signingProfiles().all()) {
            SigningItem item = new SigningItem(profile);
            signingCombo.addItem(item);
            if (profile.id().equals(selectedId)) {
                selected = item;
            }
        }
        signingCombo.setSelectedItem(selected == null ? signingCombo.getItemAt(0) : selected);
    }

    private void selectSigningProfile() {
        SigningItem item = (SigningItem) signingCombo.getSelectedItem();
        if (item == null) {
            return;
        }
        String id = item.profile == null ? null : item.profile.id();
        if (!Objects.equals(id, context.settings().selectedSigningProfileId())) {
            context.settings().selectSigningProfile(id);
            context.saveSettings();
        }
    }

    private void exit() {
        if (workbench.editors().hasUnsavedChanges() && Dialogs.confirm(this, Messages.get("mainframe.confirm.saveunsaved"))) {
            workbench.editors().saveAll();
        }
        workbench.replaceSession(null);
        dispose();
        System.exit(0);
    }

    private static JMenuItem menuItem(String text, KeyStroke accelerator, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        if (accelerator != null) {
            item.setAccelerator(accelerator);
        }
        item.addActionListener(event -> action.run());
        return item;
    }

    private static JButton toolButton(String text, String tooltip, Runnable action) {
        JButton button = new JButton(text);
        button.setToolTipText(tooltip);
        button.setFocusable(false);
        button.addActionListener(event -> action.run());
        return button;
    }

    private static final class SigningItem {

        private final SigningProfile profile;

        private SigningItem(SigningProfile profile) {
            this.profile = profile;
        }

        @Override
        public String toString() {
            return profile == null ? Messages.get("mainframe.signing.none") : profile.toString();
        }
    }

    /**
     * 창에 APK/AAB 파일을 끌어다 놓으면 연다.
     */
    private final class PackageDropHandler extends TransferHandler {

        @Override
        public boolean canImport(TransferSupport support) {
            return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
        }

        @Override
        public boolean importData(TransferSupport support) {
            try {
                @SuppressWarnings("unchecked")
                List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                files.stream()
                        .filter(file -> file.getName().endsWith(".apk") || file.getName().endsWith(".aab"))
                        .findFirst()
                        .ifPresent(file -> openPackage(file.toPath()));
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }
}
