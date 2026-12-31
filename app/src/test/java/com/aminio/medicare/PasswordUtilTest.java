package com.aminio.medicare;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.aminio.medicare.auth.PasswordUtil;

import org.junit.Test;

/** Unit tests for PBKDF2 password hashing. */
public class PasswordUtilTest {

    @Test
    public void verifyRoundTrip() {
        String hash = PasswordUtil.hash("s3cret-pass");
        assertTrue(PasswordUtil.verify("s3cret-pass", hash));
    }

    @Test
    public void wrongPasswordFails() {
        String hash = PasswordUtil.hash("correct");
        assertFalse(PasswordUtil.verify("incorrect", hash));
    }

    @Test
    public void samePasswordProducesDifferentHashes() {
        // random salt per hash
        String a = PasswordUtil.hash("same");
        String b = PasswordUtil.hash("same");
        assertNotEquals(a, b);
        assertTrue(PasswordUtil.verify("same", a));
        assertTrue(PasswordUtil.verify("same", b));
    }

    @Test
    public void tamperedHashIsRejected() {
        String hash = PasswordUtil.hash("password");
        String[] parts = hash.split("\\$");
        assertEquals("pbkdf2", parts[0]);
        // flip a char in the digest
        char[] digest = parts[3].toCharArray();
        digest[0] = digest[0] == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "$" + parts[1] + "$" + parts[2] + "$" + new String(digest);
        assertFalse(PasswordUtil.verify("password", tampered));
    }

    @Test
    public void nullStoredNeverVerifies() {
        assertFalse(PasswordUtil.verify("x", null));
    }
}
