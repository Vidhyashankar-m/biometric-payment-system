package com.biometricpay.api;

import com.biometricpay.config.DBConnection.ConnectionFactory;
import com.biometricpay.exception.PaymentException;
import com.biometricpay.model.User;
import com.biometricpay.security.BiometricHasher;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Non-breaking repository helper enabling biometric login by email or user ID
 * without modifying the existing {@code UserService} class.
 */
public class AuthRepository {

    private static final Logger LOGGER = Logger.getLogger(AuthRepository.class.getName());

    private static final String SQL_FIND_BY_EMAIL =
            "SELECT user_id, name, email, created_at FROM users WHERE email = ?";
    private static final String SQL_FIND_BY_ID =
            "SELECT user_id, name, email, created_at FROM users WHERE user_id = ?";
    private static final String SQL_FETCH_BIOMETRIC_FOR_LOGIN =
            "SELECT biometric_salt, biometric_hash FROM users WHERE user_id = ?";

    private final ConnectionFactory connectionFactory;

    public AuthRepository(ConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    /**
     * Resolves a user profile by email address or positive numeric user ID.
     * Never fetches or returns biometric salts or hashes.
     */
    public User findByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return null;
        }
        String trimmed = identifier.trim();

        boolean looksLikeEmail = trimmed.contains("@");
        if (!looksLikeEmail) {
            try {
                int userId = Integer.parseInt(trimmed);
                if (userId <= 0) {
                    return null;
                }
                return queryUserById(userId);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return queryUserByEmail(trimmed.toLowerCase());
    }

    /**
     * Verifies a user's submitted simulated biometric input during login.
     * Does not expose or log raw input, salt, or hash.
     */
    public boolean verifyBiometric(int userId, String rawBiometricInput) {
        if (userId <= 0 || rawBiometricInput == null || rawBiometricInput.isBlank()) {
            return false;
        }
        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FETCH_BIOMETRIC_FOR_LOGIN)) {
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
            LOGGER.log(Level.SEVERE, "Database error during biometric login verification.");
            throw new PaymentException("Unable to authenticate due to a database error.", ex);
        }
    }

    /**
     * Lightweight database connectivity check using the configured factory.
     */
    public boolean isDatabaseConnected() {
        try (Connection conn = connectionFactory.getConnection()) {
            return conn != null && !conn.isClosed() && conn.isValid(2);
        } catch (SQLException | PaymentException ex) {
            return false;
        }
    }

    private User queryUserByEmail(String email) {
        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_EMAIL)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapUser(rs) : null;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error while looking up user by email.");
            throw new PaymentException("Unable to look up account due to a database error.", ex);
        }
    }

    private User queryUserById(int userId) {
        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapUser(rs) : null;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error while looking up user by ID.");
            throw new PaymentException("Unable to look up account due to a database error.", ex);
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        return new User(
                rs.getInt("user_id"),
                rs.getString("name"),
                rs.getString("email"),
                ts != null ? ts.toLocalDateTime() : null
        );
    }
}
