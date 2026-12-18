package com.biometricpay.service;

import com.biometricpay.config.DBConnection;
import com.biometricpay.config.DBConnection.ConnectionFactory;
import com.biometricpay.exception.PaymentException;
import com.biometricpay.model.User;
import com.biometricpay.security.BiometricHasher;
import com.biometricpay.util.InputValidator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Handles customer registration, biometric template enrollment, and safe user retrieval.
 */
public class UserService {

    private static final Logger LOGGER = Logger.getLogger(UserService.class.getName());

    private static final String SQL_CHECK_EMAIL =
            "SELECT 1 FROM users WHERE email = ?";
    private static final String SQL_USER_EXISTS =
            "SELECT 1 FROM users WHERE user_id = ?";
    private static final String SQL_INSERT_USER =
            "INSERT INTO users (name, email, biometric_salt, biometric_hash) VALUES (?, ?, ?, ?)";
    private static final String SQL_FIND_USER_PROFILE =
            "SELECT user_id, name, email, created_at FROM users WHERE user_id = ?";

    private final ConnectionFactory connectionFactory;

    public UserService() {
        this(DBConnection::getConnection);
    }

    public UserService(ConnectionFactory connectionFactory) {
        if (connectionFactory == null) {
            throw new IllegalArgumentException("ConnectionFactory must not be null.");
        }
        this.connectionFactory = connectionFactory;
    }

    /**
     * Registers a new customer with a salted SHA-256 hash of their simulated biometric input.
     *
     * @param name              customer's full name
     * @param email             unique email address
     * @param rawBiometricInput simulated biometric template identifier (never stored raw)
     * @return generated {@code user_id}
     */
    public int registerUser(String name, String email, String rawBiometricInput) {
        String validName = InputValidator.validateRequiredText(name, "Name", 100);
        String validEmail = InputValidator.validateEmail(email);
        InputValidator.validateBiometricInput(rawBiometricInput);

        if (emailExists(validEmail)) {
            throw new PaymentException("A user with this email address is already registered.");
        }

        String salt = BiometricHasher.generateSalt();
        String biometricHash = BiometricHasher.hashBiometric(rawBiometricInput, salt);

        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT_USER, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, validName);
            ps.setString(2, validEmail);
            ps.setString(3, salt);
            ps.setString(4, biometricHash);

            int rowsAffected = ps.executeUpdate();
            if (rowsAffected != 1) {
                throw new PaymentException("User registration failed unexpectedly.");
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int generatedUserId = keys.getInt(1);
                    LOGGER.log(Level.INFO, "Registered new user with ID {0}.", generatedUserId);
                    return generatedUserId;
                }
            }
            throw new PaymentException("User was created, but no user ID was returned.");

        } catch (SQLIntegrityConstraintViolationException ex) {
            throw new PaymentException("A user with this email address is already registered.", ex);
        } catch (SQLException ex) {
            if (isUniqueConstraintViolation(ex)) {
                throw new PaymentException("A user with this email address is already registered.", ex);
            }
            LOGGER.log(Level.SEVERE, "Database error during user registration.", ex);
            throw new PaymentException("Unable to register user due to a database error.", ex);
        }
    }

    /**
     * Checks whether the given email address is already registered.
     */
    public boolean emailExists(String email) {
        String validEmail = InputValidator.validateEmail(email);
        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_CHECK_EMAIL)) {

            ps.setString(1, validEmail);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error while checking email uniqueness.", ex);
            throw new PaymentException("Unable to validate email uniqueness due to a database error.", ex);
        }
    }

    /**
     * Checks whether a user with the specified ID exists.
     */
    public boolean userExists(int userId) {
        InputValidator.validatePositiveId(userId, "User ID");
        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_USER_EXISTS)) {

            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error while checking user existence.", ex);
            throw new PaymentException("Unable to verify user due to a database error.", ex);
        }
    }

    /**
     * Retrieves non-sensitive profile details for a registered user.
     * Biometric salt and hash are intentionally excluded from this query.
     *
     * @param userId user identifier
     * @return {@link User} profile or {@code null} if not found
     */
    public User getUserById(int userId) {
        InputValidator.validatePositiveId(userId, "User ID");
        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_USER_PROFILE)) {

            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Timestamp createdAt = rs.getTimestamp("created_at");
                return new User(
                        rs.getInt("user_id"),
                        rs.getString("name"),
                        rs.getString("email"),
                        createdAt != null ? createdAt.toLocalDateTime() : null
                );
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Database error while fetching user details.", ex);
            throw new PaymentException("Unable to retrieve user details due to a database error.", ex);
        }
    }

    private boolean isUniqueConstraintViolation(SQLException ex) {
        String state = ex.getSQLState();
        return state != null && state.startsWith("23");
    }
}
