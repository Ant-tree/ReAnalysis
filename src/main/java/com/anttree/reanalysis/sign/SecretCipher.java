package com.anttree.reanalysis.sign;

import com.anttree.reanalysis.common.FileOperations;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * 저장할 비밀번호를 AES-GCM으로 암호화한다.
 * 키는 사용자 홈의 파일(소유자만 읽기 가능)에 보관하므로, 같은 계정 권한을 가진 공격자로부터는 보호하지 못한다.
 */
public final class SecretCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final Path keyFile;
    private final SecureRandom random = new SecureRandom();

    public SecretCipher(Path keyFile) {
        this.keyFile = keyFile;
    }

    public String encrypt(char[] secret) {
        byte[] plain = toBytes(secret);
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain);
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + encrypted.length)
                    .put(iv)
                    .put(encrypted)
                    .array());
        } catch (GeneralSecurityException e) {
            throw new ReAnalysisException(Messages.get("secretcipher.encrypt.failed"), e);
        } finally {
            Arrays.fill(plain, (byte) 0);
        }
    }

    public char[] decrypt(String encoded) {
        try {
            byte[] data = Base64.getDecoder().decode(encoded);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, data, 0, IV_LENGTH));
            byte[] plain = cipher.doFinal(data, IV_LENGTH, data.length - IV_LENGTH);
            CharBuffer decoded = StandardCharsets.UTF_8.decode(ByteBuffer.wrap(plain));
            char[] secret = Arrays.copyOf(decoded.array(), decoded.limit());
            Arrays.fill(decoded.array(), '\0');
            Arrays.fill(plain, (byte) 0);
            return secret;
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new ReAnalysisException(Messages.get("secretcipher.decrypt.failed"), e);
        }
    }

    private SecretKey key() {
        try {
            if (!Files.exists(keyFile)) {
                KeyGenerator generator = KeyGenerator.getInstance("AES");
                generator.init(256, random);
                Files.write(keyFile, generator.generateKey().getEncoded());
                FileOperations.restrictToOwner(keyFile);
            }
            return new SecretKeySpec(Files.readAllBytes(keyFile), "AES");
        } catch (IOException | GeneralSecurityException e) {
            throw new ReAnalysisException(Messages.get("secretcipher.key.failed", keyFile), e);
        }
    }

    private static byte[] toBytes(char[] secret) {
        ByteBuffer buffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(secret));
        byte[] bytes = Arrays.copyOf(buffer.array(), buffer.limit());
        Arrays.fill(buffer.array(), (byte) 0);
        return bytes;
    }
}
