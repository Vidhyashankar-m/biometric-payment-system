package com.biometricpay.service;

import com.biometricpay.config.DBConnection;
import com.biometricpay.config.DBConnection.ConnectionFactory;
import com.biometricpay.exception.PaymentException;
import com.biometricpay.model.Transaction;
import com.biometricpay.security.BiometricHasher;
import com.biometricpay.security.PinHasher;
import com.biometricpay.util.InputValidator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Core payment processing service implementing {@link PaymentProcessor}.
 *
 * <p>Enforces biometric authentication, account ownership verification, UPI PIN
 * verification, row-level locking ({@code SELECT ... FOR UPDATE}), ACID transaction
 * management, and full audit logging of both successful and failed attempts.</p>
 */
public class BiometricPaymentService implements PaymentProcessor {

    private static final Logger LOGGER = Logger.getLogger(BiometricPaymentService.class.getName());

    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";

    public static final String REASON_INVALID_BIOMETRIC = "INVALID_BIOMETRIC";
    public static final String REASON_INVALID_UPI_PIN = "INVALID_UPI_PIN";
    public static final String REASON_INSUFFICIENT_BALANCE = "INSUFFICIENT_BALANCE";
    public static final String REASON_ACCOUNT_NOT_FOUND = "ACCOUNT_NOT_FOUND";
    public static final String REASON_SYSTEM_ERROR = "SYSTEM_ERROR";

    private static final String SQL_FETCH_USER_BIOMETRIC =
            "SELECT user_id, biometric_salt, biometric_hash FROM users WHERE user_id = ?";

    private static final String SQL_LOCK_ACCOUNT =
            "SELECT account_id, user_id, bank_name, account_number_last4, account_balance, upi_pin_salt, upi_pin_hash "
                    + "FROM bank_accounts WHERE account_id = ? FOR UPDATE";

    private static final String SQL_DEDUCT_BALANCE =
            "UPDATE bank_accounts SET account_balance = account_balance - ? "
                    + "WHERE account_id = ? AND user_id = ? AND account_balance >= ?";

    private static final String SQL_INSERT_TRANSACTION =
            "INSERT INTO transactions (user_id, account_id, amount, status, failure_reason) "
                    + "VALUES (?, ?, ?, ?, ?)";

    private static final String SQL_FETCH_HISTORY =
            "SELECT t.txn_id, t.user_id, t.account_id, b.bank_name, b.account_number_last4, "
                    + "t.amount, t.status, t.failure_reason, t.txn_time "
                    + "FROM transactions t "
                    + "LEFT JOIN bank_accounts b ON t.account_id = b.account_id "
                    + "WHERE t.user_id = ? "
                    + "ORDER BY t.txn_time DESC, t.txn_id DESC";

    private final ConnectionFactory connectionFactory;

    public BiometricPaymentService() {
        this(DBConnection::getConnection);
    }

    public BiometricPaymentService(ConnectionFactory connectionFactory) {
        if (connectionFactory == null) {
            throw new IllegalArgumentException("ConnectionFactory must not be null.");
        }
        this.connectionFactory = connectionFactory;
    }

    /**
     * Authenticates a user's simulated biometric input prior to displaying their linked
     * bank accounts during interactive checkout. Does not expose raw input, salt, or hash.
     *
     * @param userId            registered customer ID
     * @param rawBiometricInput simulated biometric template input
     * @return true if the user exists and the biometric hash matches; false otherwise
     */
    public boolean authenticateBiometric(int userId, String rawBiometricInput) {
        InputValidator.validatePositiveId(userId, "User ID");
        InputValidator.validateBiometricInput(rawBiometricInput);

        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FETCH_USER_BIOMETRIC)) {

            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                return BiometricHasher.verifyBiometric(
                        rawBiometricInput,
                        rs.getString("biometric_salt"),
                        rs.getString("biometric_hash")
                );
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error during biometric authentication.", ex);
            throw new PaymentException("Unable to verify biometric identity due to a database error.", ex);
        }
    }

    /**
     * Executes the complete payment workflow atomically inside JDBC transactions.
     *
     * <p>Business rejections (invalid biometric, account not found/not owned, invalid PIN,
     * insufficient balance) are committed as {@code FAILED} transaction records and return
     * a descriptive failure message without modifying account balances. Input validation
     * errors (e.g., zero/negative amounts) and unexpected SQL failures throw
     * {@link PaymentException} after rolling back any uncommitted work.</p>
     */
    @Override
    public String processPayment(int userId, int accountId, String rawBiometricInput,
                                 String upiPin, BigDecimal amount) {
        InputValidator.validatePositiveId(userId, "User ID");
        InputValidator.validatePositiveId(accountId, "Account ID");
        InputValidator.validateBiometricInput(rawBiometricInput);
        BigDecimal normalizedAmount = InputValidator.validatePaymentAmount(amount);

        Integer verifiedUserId = null;
        Integer verifiedAccountId = null;

        try (Connection conn = connectionFactory.getConnection()) {
            conn.setAutoCommit(false);

            try {
                // Step 1: Verify biometric identity
                boolean biometricValid = false;
                boolean userFound = false;
                try (PreparedStatement ps = conn.prepareStatement(SQL_FETCH_USER_BIOMETRIC)) {
                    ps.setInt(1, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            userFound = true;
                            verifiedUserId = rs.getInt("user_id");
                            biometricValid = BiometricHasher.verifyBiometric(
                                    rawBiometricInput,
                                    rs.getString("biometric_salt"),
                                    rs.getString("biometric_hash")
                            );
                        }
                    }
                }

                if (!userFound || !biometricValid) {
                    int txnId = insertTransaction(conn, verifiedUserId, null, normalizedAmount,
                            STATUS_FAILED, REASON_INVALID_BIOMETRIC);
                    conn.commit();
                    LOGGER.log(Level.INFO, "Payment rejected: {0} (txnId={1}).",
                            new Object[]{REASON_INVALID_BIOMETRIC, txnId});
                    return formatFailureMessage(REASON_INVALID_BIOMETRIC, txnId,
                            "Biometric authentication failed. No amount was deducted.");
                }

                // Step 2: Lock selected bank account row and verify ownership
                int accountOwnerId;
                String bankName;
                String last4;
                BigDecimal currentBalance;
                String storedPinSalt;
                String storedPinHash;

                try (PreparedStatement ps = conn.prepareStatement(SQL_LOCK_ACCOUNT)) {
                    ps.setInt(1, accountId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            int txnId = insertTransaction(conn, verifiedUserId, null, normalizedAmount,
                                    STATUS_FAILED, REASON_ACCOUNT_NOT_FOUND);
                            conn.commit();
                            LOGGER.log(Level.INFO, "Payment rejected: {0} (txnId={1}).",
                                    new Object[]{REASON_ACCOUNT_NOT_FOUND, txnId});
                            return formatFailureMessage(REASON_ACCOUNT_NOT_FOUND, txnId,
                                    "Selected bank account was not found. No amount was deducted.");
                        }
                        accountOwnerId = rs.getInt("user_id");
                        bankName = rs.getString("bank_name");
                        last4 = rs.getString("account_number_last4");
                        currentBalance = rs.getBigDecimal("account_balance");
                        storedPinSalt = rs.getString("upi_pin_salt");
                        storedPinHash = rs.getString("upi_pin_hash");
                    }
                }

                if (accountOwnerId != userId) {
                    int txnId = insertTransaction(conn, verifiedUserId, null, normalizedAmount,
                            STATUS_FAILED, REASON_ACCOUNT_NOT_FOUND);
                    conn.commit();
                    LOGGER.log(Level.WARNING, "Ownership violation prevented for user {0} on account {1} (txnId={2}).",
                            new Object[]{userId, accountId, txnId});
                    return formatFailureMessage(REASON_ACCOUNT_NOT_FOUND, txnId,
                            "Selected bank account does not belong to this user. No amount was deducted.");
                }

                verifiedAccountId = accountId;

                // Step 3: Verify simulated UPI PIN
                if (!PinHasher.verifyPin(upiPin, storedPinSalt, storedPinHash)) {
                    int txnId = insertTransaction(conn, verifiedUserId, verifiedAccountId, normalizedAmount,
                            STATUS_FAILED, REASON_INVALID_UPI_PIN);
                    conn.commit();
                    LOGGER.log(Level.INFO, "Payment rejected: {0} (txnId={1}).",
                            new Object[]{REASON_INVALID_UPI_PIN, txnId});
                    return formatFailureMessage(REASON_INVALID_UPI_PIN, txnId,
                            "Invalid UPI PIN. No amount was deducted.");
                }

                // Step 4: Verify available balance
                if (currentBalance.compareTo(normalizedAmount) < 0) {
                    int txnId = insertTransaction(conn, verifiedUserId, verifiedAccountId, normalizedAmount,
                            STATUS_FAILED, REASON_INSUFFICIENT_BALANCE);
                    conn.commit();
                    LOGGER.log(Level.INFO, "Payment rejected: {0} (txnId={1}).",
                            new Object[]{REASON_INSUFFICIENT_BALANCE, txnId});
                    return formatFailureMessage(REASON_INSUFFICIENT_BALANCE, txnId,
                            "Insufficient balance in " + bankName + " (XXXX-" + last4 + "). "
                                    + "Available: Rs. " + currentBalance.toPlainString()
                                    + ". No amount was deducted.");
                }

                // Step 5: Atomically deduct balance and record SUCCESS transaction
                try (PreparedStatement ps = conn.prepareStatement(SQL_DEDUCT_BALANCE)) {
                    ps.setBigDecimal(1, normalizedAmount);
                    ps.setInt(2, verifiedAccountId);
                    ps.setInt(3, verifiedUserId);
                    ps.setBigDecimal(4, normalizedAmount);

                    int updatedRows = ps.executeUpdate();
                    if (updatedRows != 1) {
                        int txnId = insertTransaction(conn, verifiedUserId, verifiedAccountId, normalizedAmount,
                                STATUS_FAILED, REASON_INSUFFICIENT_BALANCE);
                        conn.commit();
                        return formatFailureMessage(REASON_INSUFFICIENT_BALANCE, txnId,
                                "Insufficient balance. No amount was deducted.");
                    }
                }

                int txnId = insertTransaction(conn, verifiedUserId, verifiedAccountId, normalizedAmount,
                        STATUS_SUCCESS, null);

                conn.commit();

                BigDecimal remainingBalance = currentBalance.subtract(normalizedAmount);
                LOGGER.log(Level.INFO, "Payment succeeded: txnId={0}, userId={1}, accountId={2}, amount={3}.",
                        new Object[]{txnId, verifiedUserId, verifiedAccountId, normalizedAmount});

                return String.format(
                        "SUCCESS | Transaction ID: %d | Bank: %s (XXXX-%s) | Amount Paid: Rs. %s | Remaining Balance: Rs. %s",
                        txnId,
                        bankName,
                        last4,
                        normalizedAmount.toPlainString(),
                        remainingBalance.toPlainString()
                );

            } catch (SQLException ex) {
                rollbackQuietly(conn);
                throw ex;
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "SQL failure during payment processing; transaction rolled back.", ex);
            recordSystemErrorSafely(verifiedUserId, verifiedAccountId, normalizedAmount);
            throw new PaymentException(
                    "Payment failed due to a system error. All balance changes were rolled back.",
                    REASON_SYSTEM_ERROR,
                    ex
            );
        }
    }

    /**
     * Retrieves the full transaction history (both successful and failed payments)
     * for the specified user, ordered most recent first.
     */
    public List<Transaction> getTransactionHistory(int userId) {
        InputValidator.validatePositiveId(userId, "User ID");

        List<Transaction> transactions = new ArrayList<>();
        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FETCH_HISTORY)) {

            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Transaction txn = new Transaction();
                    txn.setTxnId(rs.getInt("txn_id"));

                    int uid = rs.getInt("user_id");
                    txn.setUserId(rs.wasNull() ? null : uid);

                    int aid = rs.getInt("account_id");
                    txn.setAccountId(rs.wasNull() ? null : aid);

                    txn.setBankName(rs.getString("bank_name"));
                    txn.setAccountNumberLast4(rs.getString("account_number_last4"));
                    txn.setAmount(rs.getBigDecimal("amount"));
                    txn.setStatus(rs.getString("status"));
                    txn.setFailureReason(rs.getString("failure_reason"));

                    Timestamp ts = rs.getTimestamp("txn_time");
                    txn.setTxnTime(ts != null ? ts.toLocalDateTime() : null);

                    transactions.add(txn);
                }
            }
            return transactions;
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error while retrieving transaction history.", ex);
            throw new PaymentException("Unable to retrieve transaction history due to a database error.", ex);
        }
    }

    private int insertTransaction(Connection conn, Integer userId, Integer accountId,
                                  BigDecimal amount, String status, String failureReason) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT_TRANSACTION, Statement.RETURN_GENERATED_KEYS)) {
            if (userId != null) {
                ps.setInt(1, userId);
            } else {
                ps.setNull(1, Types.INTEGER);
            }
            if (accountId != null) {
                ps.setInt(2, accountId);
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            ps.setBigDecimal(3, amount);
            ps.setString(4, status);
            if (failureReason != null) {
                ps.setString(5, failureReason);
            } else {
                ps.setNull(5, Types.VARCHAR);
            }

            int rows = ps.executeUpdate();
            if (rows != 1) {
                throw new SQLException("Failed to insert transaction audit record.");
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new SQLException("Transaction record inserted, but no transaction ID was returned.");
        }
    }

    /**
     * Records a {@code SYSTEM_ERROR} audit entry inside a separate JDBC transaction boundary
     * after the primary payment transaction has rolled back. Failures during audit logging
     * are logged internally so they never mask the original payment failure.
     */
    private void recordSystemErrorSafely(Integer userId, Integer accountId, BigDecimal amount) {
        try (Connection auditConn = connectionFactory.getConnection()) {
            auditConn.setAutoCommit(false);
            try {
                insertTransaction(auditConn, userId, accountId, amount, STATUS_FAILED, REASON_SYSTEM_ERROR);
                auditConn.commit();
            } catch (SQLException auditEx) {
                rollbackQuietly(auditConn);
                LOGGER.log(Level.WARNING, "Unable to persist SYSTEM_ERROR audit record after rollback.");
            }
        } catch (SQLException connEx) {
            LOGGER.log(Level.WARNING, "Unable to open audit connection for SYSTEM_ERROR logging.");
        }
    }

    private void rollbackQuietly(Connection conn) {
        if (conn == null) {
            return;
        }
        try {
            conn.rollback();
        } catch (SQLException ex) {
            LOGGER.log(Level.WARNING, "Rollback failed after SQL error.");
        }
    }

    private String formatFailureMessage(String reason, int txnId, String detail) {
        return String.format("FAILED [%s] | Transaction ID: %d | %s", reason, txnId, detail);
    }
}
