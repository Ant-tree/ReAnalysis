package com.anttree.reanalysis.app;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.settings.AppHome;
import com.anttree.reanalysis.ui.MainFrame;
import com.anttree.reanalysis.ui.Themes;

import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * ReAnalysis 진입점. 인자로 APK/AAB 경로를 주면 시작하면서 연다.
 */
public final class ReAnalysisApplication {

    private ReAnalysisApplication() {
    }

    public static void main(String[] args) {
        configureLogging();
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("apple.awt.application.name", "ReAnalysis");
        AppContext context = new AppContext(AppHome.userDefault());
        Messages.use(context.settings().language().locale());
        Path initialFile = args.length > 0 ? Paths.get(args[0]) : null;
        SwingUtilities.invokeLater(() -> {
            Themes.apply(context.settings().theme());
            MainFrame frame = new MainFrame(context);
            frame.setVisible(true);
            if (initialFile != null) {
                frame.openPackage(initialFile);
            }
        });
    }

    /**
     * jadx는 디컴파일 실패를 많이 기록하므로 경고 이상만 출력한다.
     */
    private static void configureLogging() {
        setIfAbsent("org.slf4j.simpleLogger.defaultLogLevel", "warn");
        setIfAbsent("org.slf4j.simpleLogger.log.jadx", "error");
    }

    private static void setIfAbsent(String key, String value) {
        if (System.getProperty(key) == null) {
            System.setProperty(key, value);
        }
    }
}
