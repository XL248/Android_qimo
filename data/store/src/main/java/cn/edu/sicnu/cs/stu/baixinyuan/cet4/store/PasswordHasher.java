package cn.edu.sicnu.cs.stu.baixinyuan.cet4.store;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * 加盐哈希。不用平台 Keystore，也不用 PBKDF2（minSdk 24 上部分算法不可用），
 * 采用 SHA-256 + 随机盐 + 2000 轮迭代，纯 Java 实现，任何 Android 版本行为一致。
 */
final class PasswordHasher {

    private static final int ITERATIONS = 2000;
    private static final int SALT_BYTES = 16;

    private PasswordHasher() {
    }

    static String newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        return toHex(salt);
    }

    static String hash(String password, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] current = (salt + password).getBytes(StandardCharsets.UTF_8);
            for (int i = 0; i < ITERATIONS; i++) {
                md.reset();
                md.update(current);
                md.update(salt.getBytes(StandardCharsets.UTF_8));
                current = md.digest();
            }
            return toHex(current);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    static boolean matches(String password, String salt, String expectedHash) {
        return hash(password, salt).equalsIgnoreCase(expectedHash);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
