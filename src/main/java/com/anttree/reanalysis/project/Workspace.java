package com.anttree.reanalysis.project;

import com.anttree.reanalysis.common.FileOperations;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 입력 패키지별 작업 디렉터리(workspaces/{이름}-{해시}).
 * <ul>
 *   <li>dex: 추출한 원본 dex</li>
 *   <li>jar: dex2jar 변환 결과와 컴파일용 클래스패스</li>
 *   <li>patches: 사용자가 작성한 패치 소스</li>
 *   <li>build: 빌드 중간 산출물</li>
 *   <li>output: 최종 결과물</li>
 * </ul>
 */
public final class Workspace {

    private final Path root;

    private Workspace(Path root) {
        this.root = FileOperations.createDirectories(root);
    }

    public static Workspace forPackage(Path workspacesRoot, InputPackage input) {
        return new Workspace(workspacesRoot.resolve(input.baseName() + "-" + fingerprint(input.path())));
    }

    public Path root() {
        return root;
    }

    public Path dexDirectory() {
        return FileOperations.createDirectories(root.resolve("dex"));
    }

    public Path jarDirectory() {
        return FileOperations.createDirectories(root.resolve("jar"));
    }

    public Path patchDirectory() {
        return FileOperations.createDirectories(root.resolve("patches"));
    }

    public Path buildDirectory() {
        return FileOperations.createDirectories(root.resolve("build"));
    }

    public Path outputDirectory() {
        return FileOperations.createDirectories(root.resolve("output"));
    }

    /**
     * 같은 이름의 다른 파일과 작업 공간이 겹치지 않도록 경로, 크기, 수정 시각으로 식별자를 만든다.
     */
    private static String fingerprint(Path path) {
        try {
            String identity = path.toAbsolutePath()
                    + "|" + Files.size(path)
                    + "|" + Files.getLastModifiedTime(path).toMillis();
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                hex.append(String.format("%02x", digest[i]));
            }
            return hex.toString();
        } catch (IOException | NoSuchAlgorithmException e) {
            return "default";
        }
    }
}
