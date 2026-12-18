package com.biometricpay.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link BiometricHasher}.
 */
class BiometricHasherTest {

    @Test
    void generateSaltProducesValidNonEmptyBase64() {
        String salt = BiometricHasher.generateSalt();
        assertNotNull(salt);
        assertFalse(salt.isBlank());
        byte[] decoded = Base64.getDecoder().decode(salt);
        assertEquals(16, decoded.length);
    }

    @Test
    void generateSaltProducesUniqueValues() {
        Set<String> salts = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            salts.add(BiometricHasher.generateSalt());
        }
        assertEquals(50, salts.size(), "Generated salts should be unique");
    }

    @Test
    void hashBiometricIsDeterministicForSameInputAndSalt() {
        String salt = BiometricHasher.generateSalt();
        String hash1 = BiometricHasher.hashBiometric("BIO_USER_TEMPLATE_01", salt);
        String hash2 = BiometricHasher.hashBiometric("BIO_USER_TEMPLATE_01", salt);

        assertEquals(hash1, hash2);
    }

    @Test
    void hashBiometricDiffersForDifferentSalts() {
        String salt1 = BiometricHasher.generateSalt();
        String salt2 = BiometricHasher.generateSalt();

        String hash1 = BiometricHasher.hashBiometric("BIO_USER_TEMPLATE_01", salt1);
        String hash2 = BiometricHasher.hashBiometric("BIO_USER_TEMPLATE_01", salt2);

        assertNotEquals(hash1, hash2);
    }

    @Test
    void verifyBiometricSucceedsForMatchingTemplate() {
        String salt = BiometricHasher.generateSalt();
        String hash = BiometricHasher.hashBiometric("FP-SIM-987654", salt);

        assertTrue(BiometricHasher.verifyBiometric("FP-SIM-987654", salt, hash));
    }

    @Test
    void verifyBiometricFailsForWrongTemplateOrSalt() {
        String salt = BiometricHasher.generateSalt();
        String otherSalt = BiometricHasher.generateSalt();
        String hash = BiometricHasher.hashBiometric("FP-SIM-987654", salt);

        assertFalse(BiometricHasher.verifyBiometric("FP-SIM-000000", salt, hash));
        assertFalse(BiometricHasher.verifyBiometric("FP-SIM-987654", otherSalt, hash));
    }

    @Test
    void invalidInputsAndMalformedBase64AreHandledSafely() {
        String salt = BiometricHasher.generateSalt();
        String hash = BiometricHasher.hashBiometric("FP-SIM-123", salt);

        assertThrows(IllegalArgumentException.class, () -> BiometricHasher.hashBiometric(null, salt));
        assertThrows(IllegalArgumentException.class, () -> BiometricHasher.hashBiometric("   ", salt));
        assertThrows(IllegalArgumentException.class, () -> BiometricHasher.hashBiometric("FP-SIM-123", null));
        assertThrows(IllegalArgumentException.class, () -> BiometricHasher.hashBiometric("FP-SIM-123", "not!base64@@"));

        assertFalse(BiometricHasher.verifyBiometric(null, salt, hash));
        assertFalse(BiometricHasher.verifyBiometric("   ", salt, hash));
        assertFalse(BiometricHasher.verifyBiometric("FP-SIM-123", null, hash));
        assertFalse(BiometricHasher.verifyBiometric("FP-SIM-123", salt, null));
        assertFalse(BiometricHasher.verifyBiometric("FP-SIM-123", "!!!invalid!!!", hash));
        assertFalse(BiometricHasher.verifyBiometric("FP-SIM-123", salt, "!!!invalid!!!"));
    }
}
