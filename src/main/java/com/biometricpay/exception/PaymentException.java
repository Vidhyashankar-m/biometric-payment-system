package com.biometricpay.exception;

/**
 * Custom exception representing validation, security, ownership,
 * or persistence failures within the Biometric Payment System.
 */
public class PaymentException extends RuntimeException {

    private final String errorCode;

    public PaymentException(String message) {
        this(message, null, null);
    }

    public PaymentException(String message, String errorCode) {
        this(message, errorCode, null);
    }

    public PaymentException(String message, Throwable cause) {
        this(message, null, cause);
    }

    public PaymentException(String message, String errorCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
