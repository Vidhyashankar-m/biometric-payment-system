package com.biometricpay.config;

import com.biometricpay.exception.PaymentException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages JDBC connections to the MySQL database using externalized configuration.
 * Credentials are loaded from {@code config.properties} on the classpath (or in the
 * working directory as a fallback) and are never hardcoded or logged.
 */
public final class DBConnection {

    private static final Logger LOGGER = Logger.getLogger(DBConnection.class.getName());
    private static final String CONFIG_FILE = "config.properties";

    private static final String PROP_URL = "db.url";
    private static final String PROP_USERNAME = "db.username";
    private static final String PROP_PASSWORD = "db.password";

    private static volatile Properties cachedProperties;

    private DBConnection() {
        // Utility class; prevent instantiation.
    }

    /**
     * Functional interface allowing services to accept a custom connection source
     * (for example, an isolated in-memory database during automated testing).
     */
    @FunctionalInterface
    public interface ConnectionFactory {
        Connection getConnection() throws SQLException;
    }

    /**
     * Opens and returns a new JDBC {@link Connection} using {@code config.properties}.
     * Callers are responsible for closing the connection (prefer try-with-resources).
     *
     * @return a live MySQL JDBC connection
     * @throws SQLException if the database connection cannot be established
     */
    public static Connection getConnection() throws SQLException {
        Properties props = loadConfiguration();

        String url = props.getProperty(PROP_URL);
        String username = props.getProperty(PROP_USERNAME);
        String password = props.getProperty(PROP_PASSWORD);

        if (url == null || url.isBlank()) {
            throw new PaymentException("Database configuration error: missing 'db.url' in " + CONFIG_FILE + ".");
        }
        if (username == null || username.isBlank()) {
            throw new PaymentException("Database configuration error: missing 'db.username' in " + CONFIG_FILE + ".");
        }
        if (password == null) {
            throw new PaymentException("Database configuration error: missing 'db.password' in " + CONFIG_FILE + ".");
        }

        try {
            return DriverManager.getConnection(url.trim(), username.trim(), password);
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Failed to establish JDBC connection to configured database URL.");
            throw ex;
        }
    }

    /**
     * Tests whether database connectivity is currently available without exposing credentials.
     *
     * @return true if a connection can be opened and closed cleanly
     */
    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException | PaymentException ex) {
            LOGGER.log(Level.WARNING, "Database connectivity check failed: {0}", ex.getMessage());
            return false;
        }
    }

    private static Properties loadConfiguration() {
        Properties local = cachedProperties;
        if (local != null) {
            return local;
        }

        synchronized (DBConnection.class) {
            if (cachedProperties != null) {
                return cachedProperties;
            }

            Properties props = new Properties();
            boolean loaded = false;

            // 1. Primary source: classpath resource (src/main/resources/config.properties)
            try (InputStream is = DBConnection.class.getClassLoader().getResourceAsStream(CONFIG_FILE)) {
                if (is != null) {
                    props.load(is);
                    loaded = true;
                }
            } catch (IOException ex) {
                throw new PaymentException("Failed to read " + CONFIG_FILE + " from classpath.", ex);
            }

            // 2. Fallback: config.properties in current working directory
            if (!loaded) {
                Path fallbackPath = Path.of(CONFIG_FILE);
                if (Files.isRegularFile(fallbackPath)) {
                    try (InputStream is = Files.newInputStream(fallbackPath)) {
                        props.load(is);
                        loaded = true;
                    } catch (IOException ex) {
                        throw new PaymentException("Failed to read " + CONFIG_FILE + " from working directory.", ex);
                    }
                }
            }

            if (!loaded) {
                throw new PaymentException(
                        "Database configuration file '" + CONFIG_FILE + "' was not found. "
                                + "Copy src/main/resources/config.properties.example to "
                                + "src/main/resources/config.properties and update your MySQL credentials."
                );
            }

            cachedProperties = props;
            return props;
        }
    }
}
