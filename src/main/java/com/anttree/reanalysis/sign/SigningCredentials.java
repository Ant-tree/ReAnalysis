package com.anttree.reanalysis.sign;

import java.nio.file.Path;
import java.util.Arrays;

/**
 * 서명에 필요한 키스토어 위치와 비밀번호. 사용이 끝나면 clear()로 비밀번호를 지운다.
 */
public final class SigningCredentials implements AutoCloseable {

    private final Path keystore;
    private final String alias;
    private final char[] storePassword;
    private final char[] keyPassword;

    public SigningCredentials(
            Path keystore,
            String alias,
            char[] storePassword,
            char[] keyPassword
    ) {
        this.keystore = keystore;
        this.alias = alias;
        this.storePassword = storePassword.clone();
        this.keyPassword = keyPassword.length == 0 ? storePassword.clone() : keyPassword.clone();
    }

    public Path keystore() {
        return keystore;
    }

    public String alias() {
        return alias;
    }

    char[] storePassword() {
        return storePassword;
    }

    char[] keyPassword() {
        return keyPassword;
    }

    @Override
    public void close() {
        Arrays.fill(storePassword, '\0');
        Arrays.fill(keyPassword, '\0');
    }
}
