package com.biometricpay.service;

import com.biometricpay.config.DBConnection;
import com.biometricpay.config.DBConnection.ConnectionFactory;
import com.biometricpay.exception.PaymentException;
import com.biometricpay.model.BankAccount;
import com.biometricpay.security.PinHasher;
import com.biometricpay.util.InputValidator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages linking, querying, ownership verification, and balance checks
 * for multiple simulated bank accounts associated with a user's biometric identity.
 */
public class BankAccountService {

    private static final Logger LOGGER = Logger.getLogger(BankAccountService.class.getName());

    private static final String SQL_INSERT_ACCOUNT =
            "INSERT INTO bank_accounts "
                    + "(user_id, bank_name, account_holder, account_number_last4, account_balance, upi_pin_salt, upi_pin_hash) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)";

    private static final String SQL_FIND_BY_USER =
            "SELECT account_id, user_id, bank_name, account_holder, account_number_last4, account_balance, created_at "
                    + "FROM bank_accounts WHERE user_id = ? ORDER BY account_id ASC";

    private static final String SQL_FIND_BY_ID_AND_USER =
            "SELECT account_id, user_id, bank_name, account_holder, account_number_last4, account_balance, created_at "
                    + "FROM bank_accounts WHERE account_id = ? AND user_id = ?";

    private final ConnectionFactory connectionFactory;
    private final UserService userService;

    public BankAccountService() {
        this(DBConnection::getConnection);
    }

    public BankAccountService(ConnectionFactory connectionFactory) {
        if (connectionFactory == null) {
            throw new IllegalArgumentException("ConnectionFactory must not be null.");
        }
        this.connectionFactory = connectionFactory;
        this.userService = new UserService(connectionFactory);
    }

    /**
     * Links a new simulated bank account to an existing registered user.
     *
     * @param userId         owner's registered user ID
     * @param bankName       name of the simulated bank (e.g., SBI, HDFC Bank)
     * @param accountHolder  account holder's name
     * @param last4Digits    last 4 digits of the simulated account number
     * @param initialBalance starting balance (non-negative, up to 2 decimal places)
     * @param rawUpiPin      simulated UPI PIN (hashed using PBKDF2WithHmacSHA256)
     * @return generated {@code account_id}
     */
    public int linkBankAccount(int userId, String bankName, String accountHolder,
                               String last4Digits, BigDecimal initialBalance, String rawUpiPin) {
        InputValidator.validatePositiveId(userId, "User ID");
        String validBankName = InputValidator.validateRequiredText(bankName, "Bank name", 100);
        String validHolder = InputValidator.validateRequiredText(accountHolder, "Account holder name", 100);
        String validLast4 = InputValidator.validateLast4Digits(last4Digits);
        BigDecimal validBalance = InputValidator.validateNonNegativeBalance(initialBalance);
        InputValidator.validateUpiPin(rawUpiPin);

        if (!userService.userExists(userId)) {
            throw new PaymentException("User ID " + userId + " does not exist. Please register first.");
        }

        String pinSalt = PinHasher.generateSalt();
        String pinHash = PinHasher.hashPin(rawUpiPin, pinSalt);

        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT_ACCOUNT, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, userId);
            ps.setString(2, validBankName);
            ps.setString(3, validHolder);
            ps.setString(4, validLast4);
            ps.setBigDecimal(5, validBalance);
            ps.setString(6, pinSalt);
            ps.setString(7, pinHash);

            int rows = ps.executeUpdate();
            if (rows != 1) {
                throw new PaymentException("Failed to link bank account.");
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int accountId = keys.getInt(1);
                    LOGGER.log(Level.INFO, "Linked bank account ID {0} to user ID {1}.",
                            new Object[]{accountId, userId});
                    return accountId;
                }
            }
            throw new PaymentException("Bank account was linked, but no account ID was returned.");

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error while linking bank account.", ex);
            throw new PaymentException("Unable to link bank account due to a database error.", ex);
        }
    }

    /**
     * Retrieves all simulated bank accounts linked to the specified user.
     * PIN salts and hashes are never fetched in this query.
     */
    public List<BankAccount> getAccountsByUserId(int userId) {
        InputValidator.validatePositiveId(userId, "User ID");
        if (!userService.userExists(userId)) {
            throw new PaymentException("User ID " + userId + " does not exist.");
        }

        List<BankAccount> accounts = new ArrayList<>();
        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_USER)) {

            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    accounts.add(mapAccountRow(rs));
                }
            }
            return accounts;
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error while retrieving linked bank accounts.", ex);
            throw new PaymentException("Unable to retrieve linked bank accounts due to a database error.", ex);
        }
    }

    /**
     * Retrieves a specific bank account only if it belongs to the specified user.
     *
     * @return matching {@link BankAccount}, or {@code null} if not found / not owned by user
     */
    public BankAccount getAccountByIdAndUser(int userId, int accountId) {
        InputValidator.validatePositiveId(userId, "User ID");
        InputValidator.validatePositiveId(accountId, "Account ID");

        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID_AND_USER)) {

            ps.setInt(1, accountId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return mapAccountRow(rs);
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error while retrieving bank account.", ex);
            throw new PaymentException("Unable to retrieve bank account due to a database error.", ex);
        }
    }

    /**
     * Returns the current available balance for an account owned by the specified user.
     *
     * @throws PaymentException if the account does not exist or does not belong to the user
     */
    public BigDecimal checkBalance(int userId, int accountId) {
        BankAccount account = getAccountByIdAndUser(userId, accountId);
        if (account == null) {
            throw new PaymentException("Account ID " + accountId + " was not found for User ID " + userId + ".");
        }
        return account.getAccountBalance();
    }

    /**
     * Formats linked bank accounts as a clean console-ready summary table.
     */
    public String formatAccountsTable(List<BankAccount> accounts) {
        if (accounts == null || accounts.isEmpty()) {
            return "No bank accounts are linked to this user.";
        }
        StringBuilder sb = new StringBuilder();
        String divider = "+------------+----------------------+----------------------+---------------+------------------+\n";
        sb.append(divider);
        sb.append(String.format("| %-10s | %-20s | %-20s | %-13s | %16s |%n",
                "Account ID", "Bank", "Account Holder", "Last 4 Digits", "Balance"));
        sb.append(divider);
        for (BankAccount acc : accounts) {
            sb.append(String.format("| %-10d | %-20s | %-20s | %-13s | %16s |%n",
                    acc.getAccountId(),
                    truncate(acc.getBankName(), 20),
                    truncate(acc.getAccountHolder(), 20),
                    acc.getAccountNumberLast4(),
                    "Rs. " + acc.getAccountBalance().toPlainString()));
        }
        sb.append(divider);
        return sb.toString();
    }

    private BankAccount mapAccountRow(ResultSet rs) throws SQLException {
        Timestamp createdAt = rs.getTimestamp("created_at");
        return new BankAccount(
                rs.getInt("account_id"),
                rs.getInt("user_id"),
                rs.getString("bank_name"),
                rs.getString("account_holder"),
                rs.getString("account_number_last4"),
                rs.getBigDecimal("account_balance"),
                createdAt != null ? createdAt.toLocalDateTime() : null
        );
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen - 3) + "...";
    }
}
