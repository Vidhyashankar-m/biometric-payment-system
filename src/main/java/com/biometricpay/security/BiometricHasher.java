package com.biometricpay.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Educational biometric template hasher using a unique per-user random salt and SHA-256.
 *
 * <p><b>Important Security Note:</b> Salted SHA-256 is used strictly for educational
 * simulation with synthetic template identifiers. Production biometric systems must use
 * certified biometric template protection (cancelable biometrics / fuzzy extractors),
 * hardware-backed matching, liveness detection, and regulatory privacy controls.</p>
 */
public final class BiometricHasher {

    private static final String HASH_ALGORITHM = "SHA-256";
    private static final int SALT_LENGTH_BYTES = 16;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private BiometricHasher() {
        // Utility class; prevent instantiation.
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
     * Computes a salted SHA-256 hash of a simulated biometric template string.
     * Raw biometric input is never stored or logged.
     *
     * @param rawInput non-blank simulated biometric template input
     * @param salt     valid Base64-encoded salt
     * @return Base64-encoded SHA-256 digest
     * @throws IllegalArgumentException if input or salt is null, blank, or malformed Base64
     */
    public static String hashBiometric(String rawInput, String salt) {
        if (rawInput == null || rawInput.isBlank()) {
            throw new IllegalArgumentException("Biometric input must not be null or empty.");
        }
        byte[] saltBytes = decodeBase64(salt, "Biometric salt");
        byte[] digest = computeDigest(rawInput, saltBytes);
        return Base64.getEncoder().encodeToString(digest);
    }

    /**
     * Verifies a submitted biometric template against a stored salt and hash using
     * constant-time byte array comparison ({@link MessageDigest#isEqual}).
     *
     * @param rawInput   submitted simulated biometric input
     * @param storedSalt Base64-encoded salt retrieved from the database
     * @param storedHash Base64-encoded hash retrieved from the database
     * @return true if the input matches the stored salted hash; false otherwise
     */
    public static boolean verifyBiometric(String rawInput, String storedSalt, String storedHash) {
        if (rawInput == null || rawInput.isBlank()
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
            byte[] actualHashBytes = computeDigest(rawInput, saltBytes);
            return MessageDigest.isEqual(actualHashBytes, expectedHashBytes);
        } catch (IllegalArgumentException ex) {
            // Malformed Base64 stored values or inputs safely fail verification.
            return false;
        }
    }

    private static byte[] computeDigest(String rawInput, byte[] saltBytes) {
        try {
            MessageDigest md = MessageDigest.getInstance(HASH_ALGORITHM);
            md.update(saltBytes);
            return md.digest(rawInput.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Required hash algorithm not available: " + HASH_ALGORITHM, ex);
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
