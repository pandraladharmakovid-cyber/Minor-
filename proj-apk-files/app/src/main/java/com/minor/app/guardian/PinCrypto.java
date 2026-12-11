package com.minor.app.guardian;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Password verifier. A short PIN remains vulnerable to offline guessing. */
public final class PinCrypto {
    public static final int ITERATIONS = 210000;
    private PinCrypto() {}
    public static boolean validPin(String pin) { return pin != null && pin.matches("[0-9]{6,8}"); }
    public static byte[] newSalt() { byte[] b = new byte[16]; new SecureRandom().nextBytes(b); return b; }
    public static byte[] derive(char[] pin, byte[] salt, int iterations) throws GeneralSecurityException {
        if (pin == null || salt == null || salt.length != 16 || iterations < 100000 || iterations > 1000000)
            throw new IllegalArgumentException("Invalid PIN verifier parameters");
        PBEKeySpec spec = new PBEKeySpec(pin, salt, iterations, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        finally { spec.clearPassword(); }
    }
    public static boolean verify(String pin, byte[] salt, byte[] expected, int iterations) throws GeneralSecurityException {
        if (!validPin(pin) || expected == null || expected.length != 32) return false;
        char[] chars = pin.toCharArray(); byte[] actual = null;
        try { actual = derive(chars, salt, iterations); return MessageDigest.isEqual(actual, expected); }
        finally { Arrays.fill(chars, '\0'); if (actual != null) Arrays.fill(actual, (byte)0); }
    }
}
