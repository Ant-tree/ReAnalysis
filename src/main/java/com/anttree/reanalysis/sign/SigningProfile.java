package com.anttree.reanalysis.sign;

import java.util.UUID;

/**
 * 저장된 서명 정보. 비밀번호는 저장을 선택한 경우에만 암호화해서 보관한다.
 * JSON으로 직렬화되므로 필드 이름을 바꾸면 기존 파일과 호환되지 않는다.
 */
public final class SigningProfile {

    private String id;
    private String name;
    private String keystorePath;
    private String alias;
    private String encryptedStorePassword;
    private String encryptedKeyPassword;

    public SigningProfile() {
    }

    public SigningProfile(String name, String keystorePath, String alias) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.keystorePath = keystorePath;
        this.alias = alias;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String keystorePath() {
        return keystorePath;
    }

    public String alias() {
        return alias;
    }

    public void update(String name, String keystorePath, String alias) {
        this.name = name;
        this.keystorePath = keystorePath;
        this.alias = alias;
    }

    public boolean hasSavedPasswords() {
        return encryptedStorePassword != null && encryptedKeyPassword != null;
    }

    void savePasswords(String encryptedStorePassword, String encryptedKeyPassword) {
        this.encryptedStorePassword = encryptedStorePassword;
        this.encryptedKeyPassword = encryptedKeyPassword;
    }

    void forgetPasswords() {
        this.encryptedStorePassword = null;
        this.encryptedKeyPassword = null;
    }

    String encryptedStorePassword() {
        return encryptedStorePassword;
    }

    String encryptedKeyPassword() {
        return encryptedKeyPassword;
    }

    @Override
    public String toString() {
        return name + " (" + alias + ")";
    }
}
