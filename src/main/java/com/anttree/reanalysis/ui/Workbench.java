package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.app.AppContext;
import com.anttree.reanalysis.build.BuildOutput;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.session.AnalysisSession;
import com.anttree.reanalysis.ui.editor.EditorTabs;
import com.anttree.reanalysis.ui.panel.PatchListPanel;
import com.anttree.reanalysis.ui.tree.ClassTreePanel;

import javax.swing.JFrame;
import java.util.Optional;

/**
 * 메인 창의 구성 요소와 현재 분석 상태. 기능별 흐름(탐색, 패치, 설치)이 함께 사용한다.
 */
final class Workbench {

    private final AppContext context;
    private final JFrame frame;
    private final TaskRunner tasks;
    private final EditorTabs editors;
    private final StatusBar statusBar;
    private ClassTreePanel classTree;
    private PatchListPanel patchList;
    private AnalysisSession session;
    private BuildOutput lastBuild;

    Workbench(
            AppContext context,
            JFrame frame,
            TaskRunner tasks,
            EditorTabs editors,
            StatusBar statusBar
    ) {
        this.context = context;
        this.frame = frame;
        this.tasks = tasks;
        this.editors = editors;
        this.statusBar = statusBar;
    }

    void attachPanels(ClassTreePanel classTree, PatchListPanel patchList) {
        this.classTree = classTree;
        this.patchList = patchList;
    }

    AppContext context() {
        return context;
    }

    JFrame frame() {
        return frame;
    }

    TaskRunner tasks() {
        return tasks;
    }

    EditorTabs editors() {
        return editors;
    }

    StatusBar statusBar() {
        return statusBar;
    }

    ClassTreePanel classTree() {
        return classTree;
    }

    PatchListPanel patchList() {
        return patchList;
    }

    Optional<AnalysisSession> session() {
        return Optional.ofNullable(session);
    }

    /**
     * 열린 패키지가 없으면 안내 메시지를 보여주고 비어 있는 값을 돌려준다.
     */
    Optional<AnalysisSession> requireSession() {
        if (session == null) {
            Dialogs.info(frame, Messages.get("workbench.info.opensessionfirst"));
        }
        return Optional.ofNullable(session);
    }

    void replaceSession(AnalysisSession newSession) {
        if (session != null) {
            session.close();
        }
        session = newSession;
        lastBuild = null;
    }

    Optional<BuildOutput> lastBuild() {
        return Optional.ofNullable(lastBuild);
    }

    void rememberBuild(BuildOutput output) {
        this.lastBuild = output;
    }
}
