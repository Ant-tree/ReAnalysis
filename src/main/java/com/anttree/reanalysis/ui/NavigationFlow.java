package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.reverse.DecompiledSource;
import com.anttree.reanalysis.reverse.MemberEntry;
import com.anttree.reanalysis.reverse.NavigationTarget;
import com.anttree.reanalysis.reverse.SearchHit;
import com.anttree.reanalysis.session.AnalysisSession;
import com.anttree.reanalysis.ui.editor.CodeNavigator;
import com.anttree.reanalysis.ui.editor.DecompiledCodeTab;
import com.anttree.reanalysis.ui.editor.EditorTab;
import com.anttree.reanalysis.ui.editor.SmaliTab;

import javax.swing.SwingWorker;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 디컴파일 코드 열기와 선언 위치 이동.
 * 디컴파일은 백그라운드에서 수행하지만 빌드와 같은 단독 작업과는 겹쳐 실행할 수 있다.
 */
final class NavigationFlow {

    private final Workbench workbench;
    private final CodeNavigator patchActions;

    NavigationFlow(Workbench workbench, CodeNavigator patchActions) {
        this.workbench = workbench;
        this.patchActions = patchActions;
    }

    void openClass(ClassEntry entry) {
        openClassAt(entry, -1);
    }

    void openMember(MemberEntry member) {
        workbench.session().ifPresent(session -> inBackground(
                () -> session.decompiler().declarationPosition(member).orElse(-1),
                position -> openClassAt(member.owner(), position)
        ));
    }

    void openSmali(ClassEntry entry) {
        workbench.session().ifPresent(session -> {
            Optional<EditorTab> existing = workbench.editors().find(SmaliTab.keyOf(entry));
            if (existing.isPresent()) {
                workbench.editors().select(existing.get());
                return;
            }
            inBackground(() -> session.decompiler().smali(entry), smali -> workbench.editors().open(new SmaliTab(entry, smali)));
        });
    }

    void openSearchHit(SearchHit hit) {
        openClassAt(hit.classEntry(), hit.position());
    }

    void navigateToDeclaration(DecompiledSource source, int offset) {
        workbench.session().ifPresent(session -> inBackground(
                () -> session.decompiler().declarationAt(source, offset),
                target -> target.ifPresentOrElse(
                        this::openTarget,
                        () -> workbench.statusBar().showDetail(Messages.get("navigation.status.nodeclaration"))
                )
        ));
    }

    private void openTarget(NavigationTarget target) {
        openClassAt(target.classEntry(), target.position());
    }

    /**
     * @param position 소스 안의 위치. 0보다 작으면 요청한 클래스의 선언 위치로 이동한다.
     */
    private void openClassAt(ClassEntry entry, int position) {
        Optional<AnalysisSession> session = workbench.session();
        if (session.isEmpty()) {
            return;
        }
        workbench.statusBar().showDetail(Messages.get("navigation.status.decompiling", entry.rawName()));
        inBackground(() -> session.get().decompiler().decompile(entry), source -> {
            workbench.statusBar().showDetail(entry.rawName() + " (" + entry.dexName() + ")");
            DecompiledCodeTab tab = workbench.editors().find(DecompiledCodeTab.keyOf(source))
                    .map(existing -> (DecompiledCodeTab) existing)
                    .orElseGet(() -> {
                        DecompiledCodeTab created = new DecompiledCodeTab(source, patchActions);
                        workbench.editors().open(created);
                        return created;
                    });
            workbench.editors().select(tab);
            tab.moveTo(position >= 0 ? position : source.requestedPosition());
        });
    }

    private <T> void inBackground(Supplier<T> work, Consumer<T> onDone) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return work.get();
            }

            @Override
            protected void done() {
                try {
                    onDone.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    workbench.tasks().showError(e.getCause());
                }
            }
        }.execute();
    }
}
