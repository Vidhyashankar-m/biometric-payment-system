package com.biometricpay.service;

import java.math.BigDecimal;

/**
 * Abstraction representing a payment processor capable of executing a payment
 * using biometric authentication, bank account selection, and UPI PIN verification.
 */
public interface PaymentProcessor {

    /**
     * Validates and processes a simulated biometric payment.
     *
     * @param userId            registered customer ID
     * @param accountId         selected bank account ID belonging to the customer
     * @param rawBiometricInput simulated biometric template submitted at checkout
     * @param upiPin            simulated UPI PIN for the selected bank account
     * @param amount            monetary payment amount (positive, up to 2 decimal places)
     * @return human-readable result summary including transaction ID and remaining balance on success
     */
    String processPayment(int userId, int accountId, String rawBiometricInput, String upiPin, BigDecimal amount);
}
