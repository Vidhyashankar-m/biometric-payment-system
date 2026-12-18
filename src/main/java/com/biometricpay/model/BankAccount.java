package com.biometricpay.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Represents a simulated bank account linked to a registered user's biometric identity.
 * Monetary balances use {@link BigDecimal} to avoid floating-point rounding errors.
 * UPI PIN salts and hashes are never included in {@link #toString()}.
 */
public class BankAccount {

    private int accountId;
    private int userId;
    private String bankName;
    private String accountHolder;
    private String accountNumberLast4;
    private BigDecimal accountBalance;
    private String upiPinSalt;
    private String upiPinHash;
    private LocalDateTime createdAt;

    public BankAccount() {
    }

    public BankAccount(int accountId, int userId, String bankName, String accountHolder,
                       String accountNumberLast4, BigDecimal accountBalance, LocalDateTime createdAt) {
        this.accountId = accountId;
        this.userId = userId;
        this.bankName = bankName;
        this.accountHolder = accountHolder;
        this.accountNumberLast4 = accountNumberLast4;
        this.accountBalance = accountBalance;
        this.createdAt = createdAt;
    }

    public BankAccount(int accountId, int userId, String bankName, String accountHolder,
                       String accountNumberLast4, BigDecimal accountBalance,
                       String upiPinSalt, String upiPinHash, LocalDateTime createdAt) {
        this.accountId = accountId;
        this.userId = userId;
        this.bankName = bankName;
        this.accountHolder = accountHolder;
        this.accountNumberLast4 = accountNumberLast4;
        this.accountBalance = accountBalance;
        this.upiPinSalt = upiPinSalt;
        this.upiPinHash = upiPinHash;
        this.createdAt = createdAt;
    }

    public int getAccountId() {
        return accountId;
    }

    public void setAccountId(int accountId) {
        this.accountId = accountId;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getBankName() {
        return bankName;
    }

    public void setBankName(String bankName) {
        this.bankName = bankName;
    }

    public String getAccountHolder() {
        return accountHolder;
    }

    public void setAccountHolder(String accountHolder) {
        this.accountHolder = accountHolder;
    }

    public String getAccountNumberLast4() {
        return accountNumberLast4;
    }

    public void setAccountNumberLast4(String accountNumberLast4) {
        this.accountNumberLast4 = accountNumberLast4;
    }

    public BigDecimal getAccountBalance() {
        return accountBalance;
    }

    public void setAccountBalance(BigDecimal accountBalance) {
        this.accountBalance = accountBalance;
    }

    public String getUpiPinSalt() {
        return upiPinSalt;
    }

    public void setUpiPinSalt(String upiPinSalt) {
        this.upiPinSalt = upiPinSalt;
    }

    public String getUpiPinHash() {
        return upiPinHash;
    }

    public void setUpiPinHash(String upiPinHash) {
        this.upiPinHash = upiPinHash;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Returns a masked representation of the simulated bank account number.
     */
    public String getMaskedAccountNumber() {
        return "XXXX-" + (accountNumberLast4 != null ? accountNumberLast4 : "----");
    }

    @Override
    public String toString() {
        return "BankAccount{accountId=" + accountId
                + ", userId=" + userId
                + ", bankName='" + bankName + '\''
                + ", accountHolder='" + accountHolder + '\''
                + ", accountNumber='" + getMaskedAccountNumber() + '\''
                + ", accountBalance=" + accountBalance
                + ", createdAt=" + createdAt + '}';
    }
}
