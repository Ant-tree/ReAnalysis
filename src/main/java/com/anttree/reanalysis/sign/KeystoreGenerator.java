package com.anttree.reanalysis.sign;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ProcessResult;
import com.anttree.reanalysis.common.ProcessRunner;
import com.anttree.reanalysis.common.ReAnalysisException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

/**
 * JDK/JRE에 포함된 keytool로 새 PKCS12 키스토어를 만든다.
 * 비밀번호는 명령줄 대신 환경 변수로 전달해 프로세스 목록에 노출되지 않게 한다.
 */
public final class KeystoreGenerator {

    private static final String PASSWORD_VARIABLE = "REANALYSIS_KEYSTORE_PASSWORD";

    public void generate(
            Path keystore,
            String alias,
            char[] password,
            String distinguishedName
    ) {
        if (Files.exists(keystore)) {
            throw new ReAnalysisException(Messages.get("keystoregenerator.exists", keystore));
        }
        if (password.length < 6) {
            throw new ReAnalysisException(Messages.get("keystoregenerator.password.short"));
        }
        List<String> command = List.of(
                keytool().toString(),
                "-genkeypair",
                "-keystore", keystore.toString(),
                "-storetype", "PKCS12",
                "-alias", alias,
                "-keyalg", "RSA",
                "-keysize", "2048",
                "-validity", "10000",
                "-dname", distinguishedName,
                "-storepass:env", PASSWORD_VARIABLE,
                "-keypass:env", PASSWORD_VARIABLE
        );
        ProcessResult result = new ProcessRunner(command, Map.of(PASSWORD_VARIABLE, new String(password))).run();
        if (!result.succeeded()) {
            throw new ReAnalysisException(Messages.get("keystoregenerator.failed", result.output()));
        }
    }

    private static Path keytool() {
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        Path keytool = Paths.get(System.getProperty("java.home"), "bin", windows ? "keytool.exe" : "keytool");
        if (!Files.isRegularFile(keytool)) {
            throw new ReAnalysisException(Messages.get("keystoregenerator.keytool.missing", keytool));
        }
        return keytool;
    }
}
