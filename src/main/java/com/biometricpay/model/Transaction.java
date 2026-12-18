package com.biometricpay.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Represents a successful or failed biometric payment transaction record.
 */
public class Transaction {

    private int txnId;
    private Integer userId;
    private Integer accountId;
    private String bankName;
    private String accountNumberLast4;
    private BigDecimal amount;
    private String status;
    private String failureReason;
    private LocalDateTime txnTime;

    public Transaction() {
    }

    public Transaction(int txnId, Integer userId, Integer accountId, BigDecimal amount,
                       String status, String failureReason, LocalDateTime txnTime) {
        this.txnId = txnId;
        this.userId = userId;
        this.accountId = accountId;
        this.amount = amount;
        this.status = status;
        this.failureReason = failureReason;
        this.txnTime = txnTime;
    }

    public int getTxnId() {
        return txnId;
    }

    public void setTxnId(int txnId) {
        this.txnId = txnId;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public Integer getAccountId() {
        return accountId;
    }

    public void setAccountId(Integer accountId) {
        this.accountId = accountId;
    }

    public String getBankName() {
        return bankName;
    }

    public void setBankName(String bankName) {
        this.bankName = bankName;
    }

    public String getAccountNumberLast4() {
        return accountNumberLast4;
    }

    public void setAccountNumberLast4(String accountNumberLast4) {
        this.accountNumberLast4 = accountNumberLast4;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public LocalDateTime getTxnTime() {
        return txnTime;
    }

    public void setTxnTime(LocalDateTime txnTime) {
        this.txnTime = txnTime;
    }

    /**
     * Returns a display-friendly label for the bank account used in the transaction.
     */
    public String getAccountDisplayLabel() {
        if (bankName != null && accountNumberLast4 != null) {
            return bankName + " (XXXX-" + accountNumberLast4 + ")";
        }
        if (accountId != null) {
            return "Account #" + accountId;
        }
        return "N/A";
    }

    @Override
    public String toString() {
        return "Transaction{txnId=" + txnId
                + ", userId=" + userId
                + ", accountId=" + accountId
                + ", amount=" + amount
                + ", status='" + status + '\''
                + ", failureReason='" + failureReason + '\''
                + ", txnTime=" + txnTime + '}';
    }
}
