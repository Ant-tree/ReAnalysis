package com.anttree.reanalysis.common;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 애플리케이션 전역 로그. UI 로그 패널과 표준 에러 출력으로 동시에 전달한다.
 */
public final class AppLog {

    public enum Level {
        INFO, SUCCESS, WARN, ERROR
    }

    public interface Listener {
        void onLog(Level level, String line);
    }

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private AppLog() {
    }

    public static void addListener(Listener listener) {
        LISTENERS.add(listener);
    }

    public static void info(String message) {
        publish(Level.INFO, message);
    }

    public static void success(String message) {
        publish(Level.SUCCESS, message);
    }

    public static void warn(String message) {
        publish(Level.WARN, message);
    }

    public static void error(String message) {
        publish(Level.ERROR, message);
    }

    public static void error(String message, Throwable throwable) {
        publish(Level.ERROR, message + System.lineSeparator() + stackTraceOf(throwable));
    }

    private static void publish(Level level, String message) {
        String line = "[" + LocalTime.now().format(TIME_FORMAT) + "] " + message;
        System.err.println("[" + level + "] " + line);
        for (Listener listener : LISTENERS) {
            listener.onLog(level, line);
        }
    }

    private static String stackTraceOf(Throwable throwable) {
        StringWriter writer = new StringWriter();
        throwable.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }
}
