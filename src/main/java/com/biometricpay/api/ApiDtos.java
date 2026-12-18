package com.biometricpay.api;

import java.math.BigDecimal;
import java.util.List;

/**
 * Safe Data Transfer Objects (DTOs) for the Biometric Payment REST API.
 * None of these response DTOs contain biometric salts/hashes, raw biometric templates,
 * UPI PINs, PIN salts/hashes, or database credentials.
 */
public final class ApiDtos {

    private ApiDtos() {
    }

    public record ErrorResponse(String error, String code) {
    }

    public record HealthResponse(String status, boolean databaseConnected, String service, String simulationNotice) {
    }

    public record RegisterRequest(String name, String email, String biometricTemplate) {
    }

    public record LoginRequest(String identifier, String biometricTemplate) {
    }

    public record LinkAccountRequest(
            String bankName,
            String accountHolder,
            String last4Digits,
            BigDecimal initialBalance,
            String upiPin
    ) {
    }

    public record PaymentRequest(
            Integer accountId,
            BigDecimal amount,
            String biometricTemplate,
            String upiPin
    ) {
    }

    public record UserDto(int userId, String name, String email, String createdAt) {
    }

    public record AuthResponse(String token, String expiresAt, UserDto user) {
    }

    public record ProfileResponse(UserDto user, int linkedAccountCount, boolean biometricEnrolled,
                                  String simulationNotice) {
    }

    public record AccountDto(
            int accountId,
            String bankName,
            String accountHolder,
            String accountNumberLast4,
            String maskedAccountNumber,
            BigDecimal balance,
            String status,
            String createdAt
    ) {
    }

    public record TransactionDto(
            int txnId,
            Integer accountId,
            String bankName,
            String accountNumberLast4,
            String maskedAccountNumber,
            BigDecimal amount,
            String status,
            String failureReason,
            String txnTime,
            boolean isAuditPlaceholder
    ) {
    }

    public record PaymentResultDto(
            String status,
            Integer txnId,
            String failureReason,
            String message,
            Integer accountId,
            String bankName,
            String maskedAccountNumber,
            BigDecimal amount,
            BigDecimal remainingBalance,
            String txnTime,
            boolean isAuditPlaceholder
    ) {
    }

    public record MonthlySpendingPoint(String month, BigDecimal amount, int count) {
    }

    public record BankSpendingPoint(String bankName, BigDecimal amount, int count) {
    }

    public record DashboardSummaryDto(
            UserDto user,
            int linkedAccountCount,
            BigDecimal totalBalance,
            int successfulTransactionCount,
            int failedTransactionCount,
            int auditAttemptCount,
            BigDecimal totalSpending,
            List<AccountDto> accounts,
            List<TransactionDto> recentTransactions,
            List<MonthlySpendingPoint> monthlySpending,
            List<BankSpendingPoint> spendingByBank
    ) {
    }
}
