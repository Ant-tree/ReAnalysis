package com.anttree.reanalysis.sign;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 키스토어에서 꺼낸 개인키와 인증서 체인.
 */
public final class SigningKey {

    private static final List<String> KEYSTORE_TYPES = List.of("PKCS12", "JKS");

    private final PrivateKey privateKey;
    private final List<X509Certificate> certificates;

    private SigningKey(PrivateKey privateKey, List<X509Certificate> certificates) {
        this.privateKey = privateKey;
        this.certificates = List.copyOf(certificates);
    }

    public static SigningKey load(SigningCredentials credentials) {
        KeyStore keyStore = openKeyStore(credentials);
        try {
            if (!keyStore.containsAlias(credentials.alias())) {
                throw new ReAnalysisException(Messages.get(
                        "signingkey.alias.missing",
                        credentials.alias(),
                        String.join(", ", Collections.list(keyStore.aliases()))
                ));
            }
            PrivateKey key = (PrivateKey) keyStore.getKey(credentials.alias(), credentials.keyPassword());
            if (key == null) {
                throw new ReAnalysisException(Messages.get("signingkey.privatekey.missing", credentials.alias()));
            }
            return new SigningKey(key, chainOf(keyStore, credentials.alias()));
        } catch (GeneralSecurityException e) {
            throw new ReAnalysisException(Messages.get("signingkey.privatekey.read.failed", e.getMessage()), e);
        }
    }

    /**
     * 키스토어에 들어 있는 별칭 목록. 서명 정보를 등록할 때 선택지로 보여준다.
     */
    public static List<String> aliases(Path keystore, char[] storePassword) {
        try (SigningCredentials probe = new SigningCredentials(keystore, "", storePassword, storePassword)) {
            return Collections.list(openKeyStore(probe).aliases());
        } catch (GeneralSecurityException e) {
            throw new ReAnalysisException(Messages.get("signingkey.aliases.read.failed", e.getMessage()), e);
        }
    }

    public PrivateKey privateKey() {
        return privateKey;
    }

    public List<X509Certificate> certificates() {
        return certificates;
    }

    public CertificateSummary summary() {
        return CertificateSummary.of(certificates.get(0));
    }

    private static KeyStore openKeyStore(SigningCredentials credentials) {
        if (!Files.isRegularFile(credentials.keystore())) {
            throw new ReAnalysisException(Messages.get("signingkey.keystore.missing", credentials.keystore()));
        }
        GeneralSecurityException lastError = null;
        for (String type : KEYSTORE_TYPES) {
            try (InputStream input = Files.newInputStream(credentials.keystore())) {
                KeyStore keyStore = KeyStore.getInstance(type);
                keyStore.load(input, credentials.storePassword());
                return keyStore;
            } catch (GeneralSecurityException e) {
                lastError = e;
            } catch (IOException e) {
                if (e.getCause() instanceof java.security.UnrecoverableKeyException) {
                    throw new ReAnalysisException(Messages.get("signingkey.password.invalid"), e);
                }
                lastError = new GeneralSecurityException(e.getMessage(), e);
            }
        }
        throw new ReAnalysisException(Messages.get("signingkey.keystore.open.failed", lastError == null ? "" : lastError.getMessage()), lastError);
    }

    private static List<X509Certificate> chainOf(KeyStore keyStore, String alias) throws GeneralSecurityException {
        Certificate[] chain = keyStore.getCertificateChain(alias);
        if (chain == null || chain.length == 0) {
            throw new ReAnalysisException(Messages.get("signingkey.certificate.missing", alias));
        }
        List<X509Certificate> certificates = new ArrayList<>();
        for (Certificate certificate : chain) {
            certificates.add((X509Certificate) certificate);
        }
        return certificates;
    }
}
