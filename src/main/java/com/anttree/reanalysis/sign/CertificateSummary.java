package com.anttree.reanalysis.sign;

import com.anttree.reanalysis.common.Messages;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;

/**
 * 인증서 요약 정보(주체, 유효 기간, SHA-256 지문).
 */
public final class CertificateSummary {

    private final String subject;
    private final String validity;
    private final String sha256;

    private CertificateSummary(String subject, String validity, String sha256) {
        this.subject = subject;
        this.validity = validity;
        this.sha256 = sha256;
    }

    public static CertificateSummary of(X509Certificate certificate) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
        String validity = format.format(certificate.getNotBefore()) + " ~ " + format.format(certificate.getNotAfter());
        return new CertificateSummary(certificate.getSubjectX500Principal().getName(), validity, fingerprint(certificate));
    }

    public String describe() {
        return Messages.get("certificatesummary.subject", subject)
                + "\n" + Messages.get("certificatesummary.validity", validity)
                + "\nSHA-256: " + sha256;
    }

    private static String fingerprint(X509Certificate certificate) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded());
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < digest.length; i++) {
                hex.append(i == 0 ? "" : ":").append(String.format("%02X", digest[i]));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException | CertificateEncodingException e) {
            return Messages.get("certificatesummary.fingerprint.failed");
        }
    }
}
