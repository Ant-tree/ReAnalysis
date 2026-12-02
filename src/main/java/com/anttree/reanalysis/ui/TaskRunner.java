package com.anttree.reanalysis.ui;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ProgressSink;
import com.anttree.reanalysis.common.ReAnalysisException;

import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import java.awt.Component;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * 오래 걸리는 작업을 백그라운드에서 실행하고 결과를 UI 스레드로 전달한다. 한 번에 하나의 작업만 실행한다.
 */
public final class TaskRunner {

    @FunctionalInterface
    public interface TaskBody<T> {
        T run(ProgressSink progress) throws Exception;
    }

    private final Component owner;
    private final StatusBar statusBar;
    private boolean busy;

    public TaskRunner(Component owner, StatusBar statusBar) {
        this.owner = owner;
        this.statusBar = statusBar;
    }

    public boolean isBusy() {
        return busy;
    }

    public <T> void run(String title, TaskBody<T> body, Consumer<T> onSuccess) {
        run(title, body, onSuccess, this::showError);
    }

    public <T> void run(
            String title,
            TaskBody<T> body,
            Consumer<T> onSuccess,
            Consumer<Throwable> onFailure
    ) {
        if (busy) {
            JOptionPane.showMessageDialog(
                    owner,
                    Messages.get("taskrunner.busy.message"),
                    Messages.get("taskrunner.busy.title"),
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }
        busy = true;
        statusBar.begin(title);
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return body.run(statusBar);
            }

            @Override
            protected void done() {
                busy = false;
                try {
                    T result = get();
                    statusBar.end(Messages.get("taskrunner.status.done", title));
                    onSuccess.accept(result);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    statusBar.end(Messages.get("taskrunner.status.interrupted", title));
                } catch (ExecutionException e) {
                    statusBar.end(Messages.get("taskrunner.status.failed", title));
                    onFailure.accept(e.getCause());
                }
            }
        }.execute();
    }

    public void showError(Throwable error) {
        if (error instanceof ReAnalysisException) {
            AppLog.error(error.getMessage());
            Dialogs.error(owner, error.getMessage());
            return;
        }
        AppLog.error(Messages.get("taskrunner.log.unexpected"), error);
        Dialogs.error(owner, Messages.get("taskrunner.error.unexpected", error));
    }
}
