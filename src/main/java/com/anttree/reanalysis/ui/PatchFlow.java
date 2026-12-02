package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.build.BuildOutput;
import com.anttree.reanalysis.build.PackageRebuilder;
import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.convert.ClassPathReader;
import com.anttree.reanalysis.convert.DefaultPackage;
import com.anttree.reanalysis.patch.PatchRepository;
import com.anttree.reanalysis.patch.PatchSource;
import com.anttree.reanalysis.patch.PatchTemplate;
import com.anttree.reanalysis.patch.PatchTemplateGenerator;
import com.anttree.reanalysis.patch.compile.CompilationFailedException;
import com.anttree.reanalysis.patch.compile.CompilationResult;
import com.anttree.reanalysis.patch.compile.CompileDiagnostic;
import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.reverse.DecompiledSource;
import com.anttree.reanalysis.reverse.MemberEntry;
import com.anttree.reanalysis.session.AnalysisSession;
import com.anttree.reanalysis.ui.dialog.MemberPickerDialog;
import com.anttree.reanalysis.ui.editor.EditorTab;
import com.anttree.reanalysis.ui.editor.PatchEditorTab;

import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import java.awt.Desktop;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 패치 만들기, 편집, 컴파일 검사, 빌드.
 */
final class PatchFlow {

    private static final int SHOWN_ERRORS = 8;

    private final Workbench workbench;

    PatchFlow(Workbench workbench) {
        this.workbench = workbench;
    }

    void createPatch(ClassEntry target) {
        Optional<AnalysisSession> session = workbench.requireSession();
        if (session.isEmpty()) {
            return;
        }
        Optional<PatchSource> existing = patchFor(session.get().patches(), target);
        if (existing.isPresent()) {
            Dialogs.info(workbench.frame(), Messages.get("patchflow.info.patchexists", target.rawName()));
            openPatch(existing.get());
            return;
        }
        new MemberPickerDialog().show(workbench.frame(), target)
                .ifPresent(members -> createPatch(session.get(), target, members));
    }

    void replaceMember(MemberEntry member) {
        Optional<AnalysisSession> session = workbench.requireSession();
        if (session.isEmpty()) {
            return;
        }
        Optional<PatchSource> existing = patchFor(session.get().patches(), member.owner());
        if (existing.isEmpty()) {
            createPatch(session.get(), member.owner(), List.of(member));
            return;
        }
        PatchSource source = existing.get();
        workbench.editors().find(PatchEditorTab.keyOf(source)).ifPresent(EditorTab::save);
        withGenerator(session.get(), Messages.get("patchflow.task.replacement"), generator -> generator.insertReplacement(source.text(), member), text -> {
            source.changeText(text);
            session.get().patches().save(source);
            PatchEditorTab tab = openPatch(source);
            tab.reloadFromSource();
            tab.moveToEnd();
            AppLog.info(Messages.get("patchflow.log.added", member.owner().simpleName(), member.name()));
        });
    }

    void replaceEnclosingMember(DecompiledSource source, int offset) {
        workbench.session().ifPresent(session -> {
            Optional<MemberEntry> member = session.decompiler().enclosingMember(source, offset);
            if (member.isEmpty()) {
                Dialogs.info(workbench.frame(), Messages.get("patchflow.info.cursorinmember"));
                return;
            }
            replaceMember(member.get());
        });
    }

    void createStandaloneClass() {
        Optional<AnalysisSession> session = workbench.requireSession();
        if (session.isEmpty()) {
            return;
        }
        String suggested = session.get().manifest().packageName() + ".AddedClass";
        String className = Dialogs.input(workbench.frame(), Messages.get("patchflow.input.classname"), suggested);
        if (className == null || className.isBlank()) {
            return;
        }
        if (session.get().patches().contains(className)) {
            Dialogs.error(workbench.frame(), Messages.get("patchflow.error.duplicate", className));
            return;
        }
        JComboBox<String> dexChoice = new JComboBox<>(session.get().decompiler().catalog().dexNames().toArray(new String[0]));
        session.get().decompiler().catalog().find(DefaultPackage.restoreDotted(className).replace('.', '/'))
                .ifPresent(existing -> dexChoice.setSelectedItem(existing.dexName()));
        int answer = JOptionPane.showConfirmDialog(workbench.frame(), dexChoice, Messages.get("patchflow.dialog.dex"), JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }
        withGenerator(session.get(), Messages.get("patchflow.task.classtemplate"),
                generator -> generator.standaloneClass(className, (String) dexChoice.getSelectedItem()),
                text -> openPatch(registerPatch(session.get(), className, text)));
    }

    PatchEditorTab openPatch(PatchSource source) {
        Optional<EditorTab> existing = workbench.editors().find(PatchEditorTab.keyOf(source));
        if (existing.isPresent()) {
            workbench.editors().select(existing.get());
            return (PatchEditorTab) existing.get();
        }
        AnalysisSession session = workbench.session().orElseThrow();
        PatchEditorTab tab = new PatchEditorTab(source, session.patches());
        workbench.editors().open(tab);
        return tab;
    }

    void deletePatch(PatchSource source) {
        workbench.session().ifPresent(session -> {
            if (!Dialogs.confirm(workbench.frame(), Messages.get("patchflow.confirm.delete", source.className()))) {
                return;
            }
            workbench.editors().closeByKey(PatchEditorTab.keyOf(source));
            session.patches().delete(source);
            workbench.patchList().refresh();
        });
    }

    void compileCheck() {
        Optional<AnalysisSession> session = workbench.requireSession();
        if (session.isEmpty()) {
            return;
        }
        workbench.editors().saveAll();
        PackageRebuilder rebuilder = rebuilder(session.get());
        workbench.tasks().run(Messages.get("patchflow.task.compilecheck"), rebuilder::compile, result -> {
            showDiagnostics(result);
            if (result.isSuccess()) {
                Dialogs.info(workbench.frame(), Messages.get("patchflow.info.compiled", result.compilerName()));
            } else {
                Dialogs.error(workbench.frame(), errorSummary(result));
            }
        });
    }

    void build(Runnable afterSuccess) {
        Optional<AnalysisSession> session = workbench.requireSession();
        if (session.isEmpty()) {
            return;
        }
        workbench.editors().saveAll();
        SigningChoice signing = SigningChoice.resolve(
                workbench.frame(),
                workbench.context().settings(),
                workbench.context().signingProfiles()
        );
        if (signing.isCancelled()) {
            return;
        }
        PackageRebuilder rebuilder = rebuilder(session.get());
        workbench.tasks().run(
                Messages.get("patchflow.task.build"),
                progress -> rebuilder.build(signing.key(), progress),
                output -> {
                    workbench.editors().patchTabs().forEach(PatchEditorTab::clearDiagnostics);
                    workbench.rememberBuild(output);
                    announce(output, afterSuccess);
                },
                this::handleBuildFailure
        );
    }

    private void createPatch(AnalysisSession session, ClassEntry target, List<MemberEntry> members) {
        withGenerator(session, Messages.get("patchflow.task.patchtemplate"), generator -> {
            String className = PatchTemplateGenerator.patchClassNameFor(target, session.patches()::contains);
            return generator.createPatch(className, target, members);
        }, template -> openPatch(registerPatch(session, template)));
    }

    private PatchSource registerPatch(AnalysisSession session, PatchTemplate template) {
        return registerPatch(session, template.className(), template.text());
    }

    private PatchSource registerPatch(AnalysisSession session, String className, String text) {
        PatchSource source = session.patches().create(className, text);
        workbench.patchList().refresh();
        AppLog.info(Messages.get("patchflow.log.created", className));
        return source;
    }

    private <T> void withGenerator(
            AnalysisSession session,
            String title,
            Function<PatchTemplateGenerator, T> work,
            Consumer<T> onDone
    ) {
        workbench.tasks().run(title, progress -> {
            try (ClassPathReader platform = new ClassPathReader(List.of(workbench.context().sdk().androidJar()))) {
                return work.apply(new PatchTemplateGenerator(session.decompiler(), platform));
            }
        }, onDone);
    }

    private PackageRebuilder rebuilder(AnalysisSession session) {
        return new PackageRebuilder(session, workbench.context().sdk(), workbench.context().settings());
    }

    private void handleBuildFailure(Throwable error) {
        if (error instanceof CompilationFailedException) {
            CompilationResult result = ((CompilationFailedException) error).result();
            showDiagnostics(result);
            Dialogs.error(workbench.frame(), errorSummary(result));
            return;
        }
        workbench.tasks().showError(error);
    }

    private void showDiagnostics(CompilationResult result) {
        AnalysisSession session = workbench.session().orElseThrow();
        List<CompileDiagnostic> errors = result.errors();
        for (PatchSource source : session.patches().all()) {
            boolean hasError = errors.stream().anyMatch(error -> error.sourceClassName().equals(source.className()));
            if (hasError) {
                openPatch(source);
            }
        }
        for (PatchEditorTab tab : workbench.editors().patchTabs()) {
            tab.showDiagnostics(result.diagnostics());
        }
    }

    private static String errorSummary(CompilationResult result) {
        List<CompileDiagnostic> errors = result.errors();
        String shown = errors.stream().limit(SHOWN_ERRORS).map(CompileDiagnostic::toString).collect(Collectors.joining("\n"));
        String more = errors.size() > SHOWN_ERRORS ? Messages.get("patchflow.errors.more", errors.size() - SHOWN_ERRORS) : "";
        return Messages.get("patchflow.errors.summary", errors.size(), shown, more);
    }

    private void announce(BuildOutput output, Runnable afterSuccess) {
        String signed = output.isSigned() ? Messages.get("patchflow.build.signed") : Messages.get("patchflow.build.unsigned");
        String message = Messages.get("patchflow.build.done", output.packagePath(), signed);
        String openFolder = Messages.get("patchflow.build.openfolder");
        Object[] options = afterSuccess == null
                ? new Object[]{Messages.get("patchflow.build.ok"), openFolder}
                : new Object[]{Messages.get("patchflow.build.continue"), openFolder};
        int choice = JOptionPane.showOptionDialog(workbench.frame(), message, Messages.get("patchflow.build.title"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, options, options[0]);
        if (choice == 1) {
            openFolder(output);
        }
        if (afterSuccess != null && choice == 0) {
            afterSuccess.run();
        }
    }

    private void openFolder(BuildOutput output) {
        try {
            Desktop.getDesktop().open(output.packagePath().getParent().toFile());
        } catch (IOException | UnsupportedOperationException e) {
            Dialogs.error(workbench.frame(), Messages.get("patchflow.error.openfolder", output.packagePath().getParent()));
        }
    }

    /**
     * 대상 클래스에 대한 @Patch 소스. 소스 안의 @Patch 값으로 찾는다.
     */
    private static Optional<PatchSource> patchFor(PatchRepository repository, ClassEntry target) {
        String plain = "@Patch(\"" + target.rawName() + "\")";
        String relocated = "@Patch(\"" + DefaultPackage.NAME + "." + target.rawName() + "\")";
        return repository.all().stream()
                .filter(source -> source.text().contains(plain) || source.text().contains(relocated))
                .findFirst();
    }
}
