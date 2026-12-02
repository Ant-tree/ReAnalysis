package com.anttree.reanalysis.device;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ProcessResult;
import com.anttree.reanalysis.common.ProcessRunner;
import com.anttree.reanalysis.common.ReAnalysisException;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * adb 명령으로 디바이스 목록 조회, APK 설치/제거를 수행한다.
 */
public final class AdbClient {

    private final Path adb;

    public AdbClient(Path adb) {
        this.adb = adb;
    }

    public Path executable() {
        return adb;
    }

    public List<Device> devices() {
        ProcessResult result = new ProcessRunner(List.of(adb.toString(), "devices", "-l")).run();
        if (!result.succeeded()) {
            throw new ReAnalysisException(Messages.get("adbclient.devices.failed", result.output()));
        }
        List<Device> devices = new ArrayList<>();
        for (String line : result.lines()) {
            Device device = parseDevice(line);
            if (device != null) {
                devices.add(device);
            }
        }
        return devices;
    }

    public void install(Device device, Path apk) {
        ProcessResult result = new ProcessRunner(List.of(adb.toString(), "-s", device.serial(), "install", "-r", apk.toString())).run();
        if (!result.succeeded() || !result.output().contains("Success")) {
            throw new ReAnalysisException(Messages.get("adbclient.install.failed", result.output()) + hintFor(result.output()));
        }
    }

    public void uninstall(Device device, String packageName) {
        ProcessResult result = new ProcessRunner(List.of(adb.toString(), "-s", device.serial(), "uninstall", packageName)).run();
        if (!result.output().contains("Success")) {
            throw new ReAnalysisException(Messages.get("adbclient.uninstall.failed", result.output()));
        }
    }

    public void launch(Device device, String packageName) {
        new ProcessRunner(List.of(
                adb.toString(), "-s", device.serial(), "shell", "monkey", "-p", packageName,
                "-c", "android.intent.category.LAUNCHER", "1"
        )).run();
    }

    static String hintFor(String output) {
        if (output.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE")) {
            return "\n" + Messages.get("adbclient.hint.signature");
        }
        if (output.contains("INSTALL_FAILED_VERSION_DOWNGRADE")) {
            return "\n" + Messages.get("adbclient.hint.downgrade");
        }
        if (output.contains("INSTALL_PARSE_FAILED_NO_CERTIFICATES")) {
            return "\n" + Messages.get("adbclient.hint.unsigned");
        }
        return "";
    }

    private static Device parseDevice(String line) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("List of devices") || trimmed.startsWith("*")) {
            return null;
        }
        String[] tokens = trimmed.split("\\s+");
        if (tokens.length < 2) {
            return null;
        }
        String model = "";
        for (String token : tokens) {
            if (token.startsWith("model:")) {
                model = token.substring("model:".length());
            }
        }
        return new Device(tokens[0], tokens[1], model);
    }
}
