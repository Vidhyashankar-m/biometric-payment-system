package com.biometricpay.security;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Hashes and verifies simulated UPI PINs using PBKDF2WithHmacSHA256 with a unique
 * random salt per bank account. Raw PINs are never stored, printed, or logged,
 * and temporary character arrays are cleared after derivation.
 */
public final class PinHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int SALT_LENGTH_BYTES = 16;
    private static final int ITERATIONS = 100_000;
    private static final int KEY_LENGTH_BITS = 256;
    private static final Pattern PIN_PATTERN = Pattern.compile("^[0-9]{4,6}$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private PinHasher() {
        // Utility class; prevent instantiation.
    }

    /**
     * Checks whether a submitted string follows the allowed simulated UPI PIN format
     * (4 to 6 numeric digits).
     */
    public static boolean isValidPinFormat(String rawPin) {
        return rawPin != null && PIN_PATTERN.matcher(rawPin).matches();
    }

    /**
     * Generates a cryptographically strong random salt encoded in Base64.
     *
     * @return Base64-encoded 16-byte random salt
     */
    public static String generateSalt() {
        byte[] salt = new byte[SALT_LENGTH_BYTES];
        SECURE_RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /**
     * Derives a PBKDF2WithHmacSHA256 hash for a simulated UPI PIN.
     *
     * @param rawPin 4-to-6-digit numeric simulated UPI PIN
     * @param salt   valid Base64-encoded salt
     * @return Base64-encoded derived key
     * @throws IllegalArgumentException if PIN format or salt is invalid
     */
    public static String hashPin(String rawPin, String salt) {
        if (!isValidPinFormat(rawPin)) {
            throw new IllegalArgumentException("UPI PIN must contain 4 to 6 numeric digits.");
        }
        byte[] saltBytes = decodeBase64(salt, "UPI PIN salt");
        byte[] derived = deriveKey(rawPin, saltBytes);
        return Base64.getEncoder().encodeToString(derived);
    }

    /**
     * Verifies a submitted simulated UPI PIN against a stored salt and hash using
     * constant-time comparison ({@link MessageDigest#isEqual}).
     *
     * @param rawPin     submitted simulated UPI PIN
     * @param storedSalt Base64-encoded salt retrieved from the database
     * @param storedHash Base64-encoded hash retrieved from the database
     * @return true if the PIN matches the stored salted hash; false otherwise
     */
    public static boolean verifyPin(String rawPin, String storedSalt, String storedHash) {
        if (!isValidPinFormat(rawPin)
                || storedSalt == null || storedSalt.isBlank()
                || storedHash == null || storedHash.isBlank()) {
            return false;
        }

        try {
            byte[] saltBytes = Base64.getDecoder().decode(storedSalt.trim());
            byte[] expectedHashBytes = Base64.getDecoder().decode(storedHash.trim());
            if (saltBytes.length == 0 || expectedHashBytes.length == 0) {
                return false;
            }
            byte[] actualHashBytes = deriveKey(rawPin, saltBytes);
            return MessageDigest.isEqual(actualHashBytes, expectedHashBytes);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static byte[] deriveKey(String rawPin, byte[] saltBytes) {
        char[] pinChars = rawPin.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(pinChars, saltBytes, ITERATIONS, KEY_LENGTH_BITS);
        try {
            SecretKeyFactory skf = SecretKeyFactory.getInstance(ALGORITHM);
            return skf.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException ex) {
            throw new IllegalStateException("Failed to derive UPI PIN hash using " + ALGORITHM, ex);
        } finally {
            spec.clearPassword();
            Arrays.fill(pinChars, '\0');
        }
    }

    private static byte[] decodeBase64(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " must not be null or empty.");
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(value.trim());
            if (decoded.length == 0) {
                throw new IllegalArgumentException(label + " must not decode to empty bytes.");
            }
            return decoded;
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(label + " is not valid Base64.", ex);
        }
    }
}
