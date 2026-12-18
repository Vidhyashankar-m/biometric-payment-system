package com.biometricpay.util;

import com.biometricpay.exception.PaymentException;
import com.biometricpay.security.PinHasher;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * Reusable input validation rules shared by the service layer and console UI.
 */
public final class InputValidator {

    public static final BigDecimal MAX_MONETARY_VALUE = new BigDecimal("99999999.99");

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern LAST4_PATTERN = Pattern.compile("^[0-9]{4}$");

    private InputValidator() {
        // Utility class; prevent instantiation.
    }

    public static String validateRequiredText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new PaymentException(fieldName + " must not be empty.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new PaymentException(fieldName + " must not exceed " + maxLength + " characters.");
        }
        return trimmed;
    }

    public static String validateEmail(String email) {
        String trimmed = validateRequiredText(email, "Email", 150).toLowerCase();
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new PaymentException("Please provide a valid email address.");
        }
        return trimmed;
    }

    public static void validatePositiveId(int id, String fieldName) {
        if (id <= 0) {
            throw new PaymentException(fieldName + " must be a positive number.");
        }
    }

    public static String validateLast4Digits(String last4) {
        if (last4 == null || !LAST4_PATTERN.matcher(last4.trim()).matches()) {
            throw new PaymentException("Account number last 4 digits must contain exactly 4 numeric digits.");
        }
        return last4.trim();
    }

    public static BigDecimal validateNonNegativeBalance(BigDecimal balance) {
        if (balance == null) {
            throw new PaymentException("Initial balance is required.");
        }
        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new PaymentException("Initial balance cannot be negative.");
        }
        if (balance.scale() > 2) {
            throw new PaymentException("Initial balance must have at most two decimal places.");
        }
        if (balance.compareTo(MAX_MONETARY_VALUE) > 0) {
            throw new PaymentException("Initial balance exceeds the maximum supported value (" + MAX_MONETARY_VALUE + ").");
        }
        return balance.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static BigDecimal validatePaymentAmount(BigDecimal amount) {
        if (amount == null) {
            throw new PaymentException("Payment amount is required.");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("Payment amount must be greater than zero.");
        }
        if (amount.scale() > 2) {
            throw new PaymentException("Payment amount must have at most two decimal places.");
        }
        if (amount.compareTo(MAX_MONETARY_VALUE) > 0) {
            throw new PaymentException("Payment amount exceeds the maximum supported value (" + MAX_MONETARY_VALUE + ").");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static void validateBiometricInput(String rawBiometricInput) {
        if (rawBiometricInput == null || rawBiometricInput.isBlank()) {
            throw new PaymentException("Biometric template input must not be empty.");
        }
    }

    public static void validateUpiPin(String rawPin) {
        if (!PinHasher.isValidPinFormat(rawPin)) {
            throw new PaymentException("Simulated UPI PIN must contain 4 to 6 numeric digits.");
        }
    }
}
