package cn.edu.sicnu.cs.stu.baixinyuan.cet4.store;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 纯 JVM 用例，不依赖 Android，测哈希本身。 */
public class PasswordHasherTest {

    @Test
    public void salt_is16BytesOfHex() {
        String salt = PasswordHasher.newSalt();
        assertEquals(32, salt.length());                 // 16 字节 → 32 位 hex
        assertTrue(salt.matches("[0-9a-f]{32}"));
    }

    @Test
    public void twoSalts_differ() {
        assertFalse(PasswordHasher.newSalt().equals(PasswordHasher.newSalt()));
    }

    @Test
    public void hash_sameInputSameHash() {
        String salt = PasswordHasher.newSalt();
        assertEquals(PasswordHasher.hash("pass1234", salt), PasswordHasher.hash("pass1234", salt));
    }

    @Test
    public void hash_differentSalt_differentHash() {
        String a = PasswordHasher.hash("pass1234", PasswordHasher.newSalt());
        String b = PasswordHasher.hash("pass1234", PasswordHasher.newSalt());
        assertFalse(a.equals(b));
    }

    @Test
    public void hash_is64HexChars() {
        String hash = PasswordHasher.hash("pass1234", PasswordHasher.newSalt());
        assertEquals(64, hash.length());                 // SHA-256 → 32 字节
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }

    @Test
    public void matches_okAndNotOk() {
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash("pass1234", salt);
        assertTrue(PasswordHasher.matches("pass1234", salt, hash));
        assertFalse(PasswordHasher.matches("pass4321", salt, hash));
        assertFalse(PasswordHasher.matches("", salt, hash));
    }

    /** 库里存大写哈希也要认（equalsIgnoreCase）。 */
    @Test
    public void matches_isCaseInsensitive() {
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash("pass1234", salt);
        assertTrue(PasswordHasher.matches("pass1234", salt, hash.toUpperCase()));
    }
}
