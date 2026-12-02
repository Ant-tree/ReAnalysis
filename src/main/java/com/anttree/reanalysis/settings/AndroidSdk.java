package com.anttree.reanalysis.settings;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Android SDK에서 필요한 도구(android.jar, adb, aapt2, zipalign)의 위치를 찾는다.
 * SDK가 없으면 내장 android.jar만 사용할 수 있다.
 */
public final class AndroidSdk {

    private static final String BUNDLED_ANDROID_JAR = "android.jar";
    private static final String BUNDLED_LAMBDA_STUBS = "core-lambda-stubs.jar";
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");

    private final Path sdkRoot;
    private final AppHome home;

    public AndroidSdk(String sdkPath, AppHome home) {
        this.sdkRoot = resolveRoot(sdkPath);
        this.home = home;
    }

    public static Optional<Path> detectDefaultLocation() {
        List<Path> candidates = new ArrayList<>();
        addIfPresent(candidates, System.getenv("ANDROID_HOME"));
        addIfPresent(candidates, System.getenv("ANDROID_SDK_ROOT"));
        String userHome = System.getProperty("user.home");
        candidates.add(Paths.get(userHome, "Library", "Android", "sdk"));
        candidates.add(Paths.get(userHome, "Android", "Sdk"));
        addIfPresent(candidates, System.getenv("LOCALAPPDATA") == null
                ? null
                : Paths.get(System.getenv("LOCALAPPDATA"), "Android", "Sdk").toString());
        return candidates.stream().filter(Files::isDirectory).findFirst();
    }

    public boolean isConfigured() {
        return sdkRoot != null;
    }

    public Optional<Path> root() {
        return Optional.ofNullable(sdkRoot);
    }

    /**
     * 컴파일과 D8에 사용할 android.jar. SDK의 가장 높은 플랫폼을 우선 사용하고, 없으면 내장 파일을 사용한다.
     */
    public Path androidJar() {
        return latestPlatformJar().orElseGet(() -> bundled(BUNDLED_ANDROID_JAR));
    }

    /**
     * javac가 람다를 컴파일할 때 필요한 java.lang.invoke 스텁. android.jar에는 LambdaMetafactory가 없다.
     */
    public Path lambdaStubs() {
        return latestBuildTool(BUNDLED_LAMBDA_STUBS).orElseGet(() -> bundled(BUNDLED_LAMBDA_STUBS));
    }

    /**
     * 패치 컴파일에 사용할 부트 클래스패스(android.jar, 람다 스텁).
     */
    public List<Path> bootClasspath() {
        return List.of(androidJar(), lambdaStubs());
    }

    public Optional<Path> adb() {
        return Optional.ofNullable(sdkRoot)
                .map(root -> root.resolve("platform-tools").resolve(executable("adb")))
                .filter(Files::isRegularFile);
    }

    public Optional<Path> aapt2() {
        return latestBuildTool(executable("aapt2"));
    }

    public Optional<Path> zipalign() {
        return latestBuildTool(executable("zipalign"));
    }

    private Optional<Path> latestPlatformJar() {
        if (sdkRoot == null) {
            return Optional.empty();
        }
        return sortedChildren(sdkRoot.resolve("platforms")).stream()
                .map(platform -> platform.resolve("android.jar"))
                .filter(Files::isRegularFile)
                .findFirst();
    }

    private Optional<Path> latestBuildTool(String fileName) {
        if (sdkRoot == null) {
            return Optional.empty();
        }
        return sortedChildren(sdkRoot.resolve("build-tools")).stream()
                .map(buildTool -> buildTool.resolve(fileName))
                .filter(Files::isRegularFile)
                .findFirst();
    }

    private Path bundled(String fileName) {
        Path target = home.toolsDirectory().resolve(fileName);
        try (InputStream input = AndroidSdk.class.getResourceAsStream("/platforms/" + fileName)) {
            if (input == null) {
                throw new ReAnalysisException(Messages.get("androidsdk.bundled.missing", fileName));
            }
            if (!Files.exists(target)) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return target;
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("androidsdk.bundled.prepare.failed", fileName), e);
        }
    }

    /**
     * 하위 디렉터리를 버전 번호의 내림차순으로 정렬한다. (android-37.0, 36.0.0 형식 모두 처리)
     */
    private static List<Path> sortedChildren(Path directory) {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> children = Files.list(directory)) {
            return children.filter(Files::isDirectory)
                    .sorted(Comparator.comparing(AndroidSdk::versionKey, AndroidSdk::compareVersions).reversed())
                    .collect(Collectors.toList());
        } catch (IOException e) {
            return List.of();
        }
    }

    private static List<Integer> versionKey(Path path) {
        List<Integer> numbers = new ArrayList<>();
        for (String token : path.getFileName().toString().split("[^0-9]+")) {
            if (!token.isEmpty()) {
                numbers.add(Integer.parseInt(token));
            }
        }
        return numbers;
    }

    private static int compareVersions(List<Integer> left, List<Integer> right) {
        for (int i = 0; i < Math.min(left.size(), right.size()); i++) {
            int compared = Integer.compare(left.get(i), right.get(i));
            if (compared != 0) {
                return compared;
            }
        }
        return Integer.compare(left.size(), right.size());
    }

    private static Path resolveRoot(String sdkPath) {
        if (sdkPath == null || sdkPath.isBlank()) {
            return null;
        }
        Path path = Paths.get(sdkPath.trim());
        return Files.isDirectory(path) ? path : null;
    }

    private static String executable(String name) {
        return WINDOWS ? name + ".exe" : name;
    }

    private static void addIfPresent(List<Path> candidates, String path) {
        if (path != null && !path.isBlank()) {
            candidates.add(Paths.get(path));
        }
    }
}
