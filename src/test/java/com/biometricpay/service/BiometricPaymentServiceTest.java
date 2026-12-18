package com.biometricpay.service;

import com.biometricpay.config.DBConnection.ConnectionFactory;
import com.biometricpay.exception.PaymentException;
import com.biometricpay.model.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration-style JUnit 5 tests for {@link BiometricPaymentService}, {@link UserService},
 * and {@link BankAccountService}.
 *
 * <p>Uses an isolated per-test H2 in-memory database configured in MySQL compatibility mode
 * so tests run reliably without touching real bank data or requiring an external MySQL instance.
 * Full MySQL 8+ DDL compatibility is defined in {@code sql/schema.sql}.</p>
 */
class BiometricPaymentServiceTest {

    private String jdbcUrl;
    private ConnectionFactory connectionFactory;
    private UserService userService;
    private BankAccountService bankAccountService;
    private BiometricPaymentService paymentService;

    private int aliceId;
    private int aliceSbiAccountId;
    private int aliceHdfcAccountId;
    private int bobId;
    private int bobAccountId;

    @BeforeEach
    void setUp() throws SQLException {
        jdbcUrl = "jdbc:h2:mem:biometric_test_" + UUID.randomUUID()
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000";
        connectionFactory = () -> DriverManager.getConnection(jdbcUrl, "sa", "");
        initializeSchema();

        userService = new UserService(connectionFactory);
        bankAccountService = new BankAccountService(connectionFactory);
        paymentService = new BiometricPaymentService(connectionFactory);

        aliceId = userService.registerUser("Alice Sharma", "alice@example.com", "BIO-ALICE-001");
        aliceSbiAccountId = bankAccountService.linkBankAccount(
                aliceId, "SBI", "Alice Sharma", "1234", new BigDecimal("5000.00"), "1234");
        aliceHdfcAccountId = bankAccountService.linkBankAccount(
                aliceId, "HDFC Bank", "Alice Sharma", "5678", new BigDecimal("2500.00"), "567890");

        bobId = userService.registerUser("Bob Verma", "bob@example.com", "BIO-BOB-002");
        bobAccountId = bankAccountService.linkBankAccount(
                bobId, "ICICI Bank", "Bob Verma", "9012", new BigDecimal("3000.00"), "9999");
    }

    private void initializeSchema() throws SQLException {
        try (Connection conn = connectionFactory.getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.execute("""
                    CREATE TABLE users (
                        user_id        INT AUTO_INCREMENT PRIMARY KEY,
                        name           VARCHAR(100) NOT NULL,
                        email          VARCHAR(150) NOT NULL UNIQUE,
                        biometric_salt VARCHAR(64)  NOT NULL,
                        biometric_hash VARCHAR(255) NOT NULL,
                        created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            stmt.execute("""
                    CREATE TABLE bank_accounts (
                        account_id           INT AUTO_INCREMENT PRIMARY KEY,
                        user_id              INT           NOT NULL,
                        bank_name            VARCHAR(100)  NOT NULL,
                        account_holder       VARCHAR(100)  NOT NULL,
                        account_number_last4 CHAR(4)       NOT NULL,
                        account_balance      DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                        upi_pin_salt         VARCHAR(64)   NOT NULL,
                        upi_pin_hash         VARCHAR(255)  NOT NULL,
                        created_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY (user_id) REFERENCES users (user_id),
                        CHECK (account_balance >= 0.00)
                    )
                    """);

            stmt.execute("""
                    CREATE TABLE transactions (
                        txn_id         INT AUTO_INCREMENT PRIMARY KEY,
                        user_id        INT           NULL,
                        account_id     INT           NULL,
                        amount         DECIMAL(10,2) NOT NULL,
                        status         VARCHAR(20)   NOT NULL,
                        failure_reason VARCHAR(100)  NULL,
                        txn_time       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY (user_id) REFERENCES users (user_id),
                        FOREIGN KEY (account_id) REFERENCES bank_accounts (account_id),
                        CHECK (amount > 0.00),
                        CHECK (status IN ('SUCCESS', 'FAILED'))
                    )
                    """);
        }
    }

    @Test
    void testSuccessfulBiometricAuthentication() {
        assertTrue(paymentService.authenticateBiometric(aliceId, "BIO-ALICE-001"));
        assertFalse(paymentService.authenticateBiometric(aliceId, "BIO-WRONG-999"));
        assertFalse(paymentService.authenticateBiometric(9999, "BIO-ALICE-001"));
    }

    @Test
    void testDuplicateEmailRegistrationRejected() {
        assertThrows(PaymentException.class,
                () -> userService.registerUser("Alice Duplicate", "alice@example.com", "BIO-OTHER"));
    }

    @Test
    void testInvalidBiometricRejectsPaymentAndLogsFailure() {
        String result = paymentService.processPayment(
                aliceId, aliceSbiAccountId, "BIO-WRONG", "1234", new BigDecimal("500.00"));

        assertTrue(result.startsWith("FAILED [INVALID_BIOMETRIC]"));
        assertEquals(new BigDecimal("5000.00"), bankAccountService.checkBalance(aliceId, aliceSbiAccountId));

        List<Transaction> history = paymentService.getTransactionHistory(aliceId);
        assertEquals(1, history.size());
        assertEquals("FAILED", history.get(0).getStatus());
        assertEquals("INVALID_BIOMETRIC", history.get(0).getFailureReason());
    }

    @Test
    void testCorrectUpiPinAndSuccessfulPaymentDeductionAndRecord() {
        String result = paymentService.processPayment(
                aliceId, aliceSbiAccountId, "BIO-ALICE-001", "1234", new BigDecimal("1250.50"));

        assertTrue(result.startsWith("SUCCESS"));
        assertTrue(result.contains("3749.50"));
        assertEquals(new BigDecimal("3749.50"), bankAccountService.checkBalance(aliceId, aliceSbiAccountId));
        // Second linked bank account must remain untouched.
        assertEquals(new BigDecimal("2500.00"), bankAccountService.checkBalance(aliceId, aliceHdfcAccountId));

        List<Transaction> history = paymentService.getTransactionHistory(aliceId);
        assertEquals(1, history.size());
        assertEquals("SUCCESS", history.get(0).getStatus());
        assertEquals(new BigDecimal("1250.50"), history.get(0).getAmount());
        assertEquals(aliceSbiAccountId, history.get(0).getAccountId());
    }

    @Test
    void testMultiBankSelectionUsesSixDigitPinOnSecondAccount() {
        String result = paymentService.processPayment(
                aliceId, aliceHdfcAccountId, "BIO-ALICE-001", "567890", new BigDecimal("500.00"));

        assertTrue(result.startsWith("SUCCESS"));
        assertEquals(new BigDecimal("5000.00"), bankAccountService.checkBalance(aliceId, aliceSbiAccountId));
        assertEquals(new BigDecimal("2000.00"), bankAccountService.checkBalance(aliceId, aliceHdfcAccountId));
    }

    @Test
    void testIncorrectUpiPinRejectsPaymentWithoutDeduction() {
        String result = paymentService.processPayment(
                aliceId, aliceSbiAccountId, "BIO-ALICE-001", "0000", new BigDecimal("500.00"));

        assertTrue(result.startsWith("FAILED [INVALID_UPI_PIN]"));
        assertEquals(new BigDecimal("5000.00"), bankAccountService.checkBalance(aliceId, aliceSbiAccountId));

        List<Transaction> history = paymentService.getTransactionHistory(aliceId);
        assertEquals(1, history.size());
        assertEquals("FAILED", history.get(0).getStatus());
        assertEquals("INVALID_UPI_PIN", history.get(0).getFailureReason());
    }

    @Test
    void testInsufficientBalanceRejectsPaymentWithoutDeduction() {
        String result = paymentService.processPayment(
                aliceId, aliceHdfcAccountId, "BIO-ALICE-001", "567890", new BigDecimal("9999.00"));

        assertTrue(result.startsWith("FAILED [INSUFFICIENT_BALANCE]"));
        assertEquals(new BigDecimal("2500.00"), bankAccountService.checkBalance(aliceId, aliceHdfcAccountId));

        List<Transaction> history = paymentService.getTransactionHistory(aliceId);
        assertEquals(1, history.size());
        assertEquals("FAILED", history.get(0).getStatus());
        assertEquals("INSUFFICIENT_BALANCE", history.get(0).getFailureReason());
    }

    @Test
    void testAccountOwnershipViolationIsPrevented() {
        // Alice tries to pay from Bob's ICICI account.
        String result = paymentService.processPayment(
                aliceId, bobAccountId, "BIO-ALICE-001", "9999", new BigDecimal("100.00"));

        assertTrue(result.startsWith("FAILED [ACCOUNT_NOT_FOUND]"));
        assertEquals(new BigDecimal("3000.00"), bankAccountService.checkBalance(bobId, bobAccountId));

        List<Transaction> history = paymentService.getTransactionHistory(aliceId);
        assertEquals(1, history.size());
        assertEquals("FAILED", history.get(0).getStatus());
        assertEquals("ACCOUNT_NOT_FOUND", history.get(0).getFailureReason());
    }

    @Test
    void testNonExistentUserRejectsPayment() {
        String result = paymentService.processPayment(
                99999, aliceSbiAccountId, "BIO-ALICE-001", "1234", new BigDecimal("100.00"));

        assertTrue(result.startsWith("FAILED [INVALID_BIOMETRIC]"));
        assertEquals(new BigDecimal("5000.00"), bankAccountService.checkBalance(aliceId, aliceSbiAccountId));
    }

    @Test
    void testNonExistentBankAccountRejectsPayment() {
        String result = paymentService.processPayment(
                aliceId, 88888, "BIO-ALICE-001", "1234", new BigDecimal("100.00"));

        assertTrue(result.startsWith("FAILED [ACCOUNT_NOT_FOUND]"));
        List<Transaction> history = paymentService.getTransactionHistory(aliceId);
        assertEquals(1, history.size());
        assertEquals("ACCOUNT_NOT_FOUND", history.get(0).getFailureReason());
    }

    @Test
    void testZeroAndNegativeAndInvalidScalePaymentsThrowException() {
        assertThrows(PaymentException.class, () -> paymentService.processPayment(
                aliceId, aliceSbiAccountId, "BIO-ALICE-001", "1234", BigDecimal.ZERO));
        assertThrows(PaymentException.class, () -> paymentService.processPayment(
                aliceId, aliceSbiAccountId, "BIO-ALICE-001", "1234", new BigDecimal("-50.00")));
        assertThrows(PaymentException.class, () -> paymentService.processPayment(
                aliceId, aliceSbiAccountId, "BIO-ALICE-001", "1234", new BigDecimal("10.123")));

        assertEquals(new BigDecimal("5000.00"), bankAccountService.checkBalance(aliceId, aliceSbiAccountId));
    }

    @Test
    void testSqlFailureRollsBackBalanceDeductionAndRecordsSystemError() {
        AtomicInteger connectionCount = new AtomicInteger(0);
        // Inject a SQL failure on the SUCCESS transaction INSERT inside the first connection,
        // after the UPDATE bank_accounts statement has already executed.
        ConnectionFactory failingFactory = () -> {
            Connection realConn = connectionFactory.getConnection();
            int callIndex = connectionCount.incrementAndGet();
            if (callIndex != 1) {
                return realConn;
            }
            return wrapConnectionFailingOnSuccessInsert(realConn);
        };

        BiometricPaymentService failingService = new BiometricPaymentService(failingFactory);

        PaymentException thrown = assertThrows(PaymentException.class, () ->
                failingService.processPayment(
                        aliceId, aliceSbiAccountId, "BIO-ALICE-001", "1234", new BigDecimal("700.00")));
        assertEquals("SYSTEM_ERROR", thrown.getErrorCode());

        // Balance MUST be rolled back to its original value.
        assertEquals(new BigDecimal("5000.00"), bankAccountService.checkBalance(aliceId, aliceSbiAccountId));

        // Separate audit transaction should have persisted SYSTEM_ERROR.
        List<Transaction> history = paymentService.getTransactionHistory(aliceId);
        assertEquals(1, history.size());
        assertEquals("FAILED", history.get(0).getStatus());
        assertEquals("SYSTEM_ERROR", history.get(0).getFailureReason());
    }

    @Test
    void testConcurrentPaymentsNeverCauseNegativeBalance() throws Exception {
        // Account has Rs. 2500.00. Fire 5 simultaneous Rs. 1000.00 payments.
        // Exactly 2 should succeed and 3 should fail with INSUFFICIENT_BALANCE.
        int threads = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await();
                return paymentService.processPayment(
                        aliceId, aliceHdfcAccountId, "BIO-ALICE-001", "567890", new BigDecimal("1000.00"));
            }));
        }

        readyLatch.await();
        startLatch.countDown();

        int successCount = 0;
        int insufficientCount = 0;
        for (Future<String> future : futures) {
            String result = future.get();
            if (result.startsWith("SUCCESS")) {
                successCount++;
            } else if (result.startsWith("FAILED [INSUFFICIENT_BALANCE]")) {
                insufficientCount++;
            }
        }
        executor.shutdown();

        assertEquals(2, successCount, "Only 2 payments of Rs. 1000 should succeed from Rs. 2500 balance");
        assertEquals(3, insufficientCount, "Remaining 3 payments must fail with INSUFFICIENT_BALANCE");
        assertEquals(new BigDecimal("500.00"), bankAccountService.checkBalance(aliceId, aliceHdfcAccountId));
    }

    private Connection wrapConnectionFailingOnSuccessInsert(Connection realConn) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("prepareStatement".equals(method.getName())
                            && args != null && args.length >= 1
                            && args[0] instanceof String sql
                            && sql.startsWith("INSERT INTO transactions")) {
                        PreparedStatement realPs = (PreparedStatement) invokeTarget(method, realConn, args);
                        return wrapStatementThrowingOnExecute(realPs);
                    }
                    return invokeTarget(method, realConn, args);
                }
        );
    }

    private PreparedStatement wrapStatementThrowingOnExecute(PreparedStatement realPs) {
        return (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> {
                    if ("executeUpdate".equals(method.getName())) {
                        throw new SQLException("Simulated SQL failure during transaction insert");
                    }
                    return invokeTarget(method, realPs, args);
                }
        );
    }

    private Object invokeTarget(java.lang.reflect.Method method, Object target, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException ex) {
            throw ex.getTargetException();
        }
    }
}
