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
 * Unit tests for {@link PinHasher}.
 */
class PinHasherTest {

    @Test
    void generateSaltProducesUniqueValidSalts() {
        Set<String> salts = new HashSet<>();
        for (int i = 0; i < 25; i++) {
            String salt = PinHasher.generateSalt();
            assertNotNull(salt);
            assertEquals(16, Base64.getDecoder().decode(salt).length);
            salts.add(salt);
        }
        assertEquals(25, salts.size());
    }

    @Test
    void verifyPinSucceedsForCorrect4And6DigitPins() {
        String salt4 = PinHasher.generateSalt();
        String hash4 = PinHasher.hashPin("1234", salt4);
        assertTrue(PinHasher.verifyPin("1234", salt4, hash4));

        String salt6 = PinHasher.generateSalt();
        String hash6 = PinHasher.hashPin("654321", salt6);
        assertTrue(PinHasher.verifyPin("654321", salt6, hash6));
    }

    @Test
    void verifyPinFailsForIncorrectPin() {
        String salt = PinHasher.generateSalt();
        String hash = PinHasher.hashPin("2468", salt);

        assertFalse(PinHasher.verifyPin("2469", salt, hash));
        assertFalse(PinHasher.verifyPin("246800", salt, hash));
    }

    @Test
    void hashPinDiffersWithDifferentSalts() {
        String salt1 = PinHasher.generateSalt();
        String salt2 = PinHasher.generateSalt();

        String hash1 = PinHasher.hashPin("4321", salt1);
        String hash2 = PinHasher.hashPin("4321", salt2);

        assertNotEquals(hash1, hash2);
    }

    @Test
    void invalidPinFormatsAndMalformedSaltsAreRejected() {
        String salt = PinHasher.generateSalt();
        String hash = PinHasher.hashPin("1234", salt);

        assertThrows(IllegalArgumentException.class, () -> PinHasher.hashPin(null, salt));
        assertThrows(IllegalArgumentException.class, () -> PinHasher.hashPin("", salt));
        assertThrows(IllegalArgumentException.class, () -> PinHasher.hashPin("12", salt));
        assertThrows(IllegalArgumentException.class, () -> PinHasher.hashPin("1234567", salt));
        assertThrows(IllegalArgumentException.class, () -> PinHasher.hashPin("12ab", salt));
        assertThrows(IllegalArgumentException.class, () -> PinHasher.hashPin("1234", "invalid@@salt"));

        assertFalse(PinHasher.verifyPin(null, salt, hash));
        assertFalse(PinHasher.verifyPin("12ab", salt, hash));
        assertFalse(PinHasher.verifyPin("123", salt, hash));
        assertFalse(PinHasher.verifyPin("1234", "invalid@@salt", hash));
        assertFalse(PinHasher.verifyPin("1234", salt, "invalid@@hash"));
    }
}
