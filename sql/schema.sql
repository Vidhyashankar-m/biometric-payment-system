-- =============================================================================
-- Phone-Free & Card-Free Multi-Bank Biometric Payment System
-- Database Schema (MySQL 8+)
-- Educational simulation only - no real biometric or banking data is stored.
-- =============================================================================

CREATE DATABASE IF NOT EXISTS biometric_payment_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE biometric_payment_db;

-- -----------------------------------------------------------------------------
-- Table 1: users
-- Stores registered customers and salted SHA-256 biometric template hashes.
-- Raw biometric inputs are never stored.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    user_id        INT AUTO_INCREMENT PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    email          VARCHAR(150) NOT NULL,
    biometric_salt VARCHAR(64)  NOT NULL,
    biometric_hash VARCHAR(255) NOT NULL,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_users_email UNIQUE (email)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- Table 2: bank_accounts
-- Stores multiple simulated bank accounts linked to a registered user.
-- Only the last 4 digits of the account number and salted PBKDF2 PIN hash
-- are stored. Balances use DECIMAL(10,2) and cannot be negative.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS bank_accounts (
    account_id           INT AUTO_INCREMENT PRIMARY KEY,
    user_id              INT            NOT NULL,
    bank_name            VARCHAR(100)   NOT NULL,
    account_holder       VARCHAR(100)   NOT NULL,
    account_number_last4 CHAR(4)        NOT NULL,
    account_balance      DECIMAL(10,2)  NOT NULL DEFAULT 0.00,
    upi_pin_salt         VARCHAR(64)    NOT NULL,
    upi_pin_hash         VARCHAR(255)   NOT NULL,
    created_at           TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_bank_accounts_user
        FOREIGN KEY (user_id) REFERENCES users (user_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT chk_account_balance_non_negative
        CHECK (account_balance >= 0.00),
    CONSTRAINT chk_account_number_last4_digits
        CHECK (account_number_last4 REGEXP '^[0-9]{4}$'),

    INDEX idx_bank_accounts_user_id (user_id)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- Table 3: transactions
-- Preserves both successful and failed payment records for auditability.
-- user_id and account_id are nullable so failed attempts before account/user
-- resolution can still be recorded safely.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS transactions (
    txn_id         INT AUTO_INCREMENT PRIMARY KEY,
    user_id        INT           NULL,
    account_id     INT           NULL,
    amount         DECIMAL(10,2) NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    failure_reason VARCHAR(100)  NULL,
    txn_time       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_transactions_user
        FOREIGN KEY (user_id) REFERENCES users (user_id)
        ON DELETE SET NULL
        ON UPDATE CASCADE,
    CONSTRAINT fk_transactions_account
        FOREIGN KEY (account_id) REFERENCES bank_accounts (account_id)
        ON DELETE SET NULL
        ON UPDATE CASCADE,
    CONSTRAINT chk_txn_amount_positive
        CHECK (amount > 0.00),
    CONSTRAINT chk_txn_status_valid
        CHECK (status IN ('SUCCESS', 'FAILED')),
    CONSTRAINT chk_txn_failure_reason_valid
        CHECK (failure_reason IS NULL OR failure_reason IN (
            'INVALID_BIOMETRIC',
            'INVALID_UPI_PIN',
            'INSUFFICIENT_BALANCE',
            'ACCOUNT_NOT_FOUND',
            'SYSTEM_ERROR'
        )),
    CONSTRAINT chk_txn_status_reason_consistency
        CHECK (
            (status = 'SUCCESS' AND failure_reason IS NULL)
            OR (status = 'FAILED' AND failure_reason IS NOT NULL)
        ),

    INDEX idx_transactions_user_time (user_id, txn_time),
    INDEX idx_transactions_account_time (account_id, txn_time),
    INDEX idx_transactions_status (status)
) ENGINE=InnoDB;
