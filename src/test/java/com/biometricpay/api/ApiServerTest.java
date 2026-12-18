package com.biometricpay.api;

import com.biometricpay.config.DBConnection.ConnectionFactory;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end HTTP tests for {@link ApiServer} using an isolated H2 in-memory database.
 */
class ApiServerTest {

    private ApiServer apiServer;
    private HttpClient httpClient;
    private String baseUrl;
    private ConnectionFactory connectionFactory;

    @BeforeEach
    void setUp() throws Exception {
        String jdbcUrl = "jdbc:h2:mem:api_test_" + UUID.randomUUID()
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000";
        connectionFactory = () -> DriverManager.getConnection(jdbcUrl, "sa", "");
        initSchema();

        apiServer = new ApiServer("127.0.0.1", 0, connectionFactory);
        apiServer.start();
        baseUrl = "http://127.0.0.1:" + apiServer.getPort();
        httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterEach
    void tearDown() {
        if (apiServer != null) {
            apiServer.stop();
        }
    }

    private void initSchema() throws SQLException {
        try (Connection conn = connectionFactory.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE users (
                        user_id INT AUTO_INCREMENT PRIMARY KEY,
                        name VARCHAR(100) NOT NULL,
                        email VARCHAR(150) NOT NULL UNIQUE,
                        biometric_salt VARCHAR(64) NOT NULL,
                        biometric_hash VARCHAR(255) NOT NULL,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )""");
            stmt.execute("""
                    CREATE TABLE bank_accounts (
                        account_id INT AUTO_INCREMENT PRIMARY KEY,
                        user_id INT NOT NULL,
                        bank_name VARCHAR(100) NOT NULL,
                        account_holder VARCHAR(100) NOT NULL,
                        account_number_last4 CHAR(4) NOT NULL,
                        account_balance DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                        upi_pin_salt VARCHAR(64) NOT NULL,
                        upi_pin_hash VARCHAR(255) NOT NULL,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY (user_id) REFERENCES users (user_id),
                        CHECK (account_balance >= 0.00)
                    )""");
            stmt.execute("""
                    CREATE TABLE transactions (
                        txn_id INT AUTO_INCREMENT PRIMARY KEY,
                        user_id INT NULL,
                        account_id INT NULL,
                        amount DECIMAL(10,2) NOT NULL,
                        status VARCHAR(20) NOT NULL,
                        failure_reason VARCHAR(100) NULL,
                        txn_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY (user_id) REFERENCES users (user_id),
                        FOREIGN KEY (account_id) REFERENCES bank_accounts (account_id),
                        CHECK (amount > 0.00),
                        CHECK (status IN ('SUCCESS', 'FAILED'))
                    )""");
        }
    }

    @Test
    void healthAndCorsPreflightWorkCorrectly() throws Exception {
        HttpResponse<String> health = httpClient.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, health.statusCode());
        JsonObject body = JsonParser.parseString(health.body()).getAsJsonObject();
        assertEquals("UP", body.get("status").getAsString());
        assertTrue(body.get("databaseConnected").getAsBoolean());

        HttpResponse<String> preflight = httpClient.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/payments"))
                        .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                        .header("Origin", "http://localhost:5173")
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(204, preflight.statusCode());
        assertEquals("http://localhost:5173",
                preflight.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
    }

    @Test
    void protectedEndpointRejectsMissingOrInvalidToken() throws Exception {
        HttpResponse<String> missing = httpClient.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/accounts")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, missing.statusCode());

        HttpResponse<String> invalid = httpClient.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/profile"))
                        .header("Authorization", "Bearer invalid-token-value")
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, invalid.statusCode());
    }

    @Test
    void fullAuthAccountPaymentIdempotencyAndDashboardFlow() throws Exception {
        // 1. Register Alice
        HttpResponse<String> regResp = post("/api/auth/register", null, null,
                """
                        {"name":"Alice","email":"alice@test.com","biometricTemplate":"BIO_ALICE"}
                        """);
        assertEquals(201, regResp.statusCode());
        assertFalse(regResp.body().contains("BIO_ALICE"));
        assertFalse(regResp.body().contains("Salt"));
        JsonObject regJson = JsonParser.parseString(regResp.body()).getAsJsonObject();
        String aliceToken = regJson.get("token").getAsString();
        int aliceId = regJson.getAsJsonObject("user").get("userId").getAsInt();

        // 2. Duplicate email rejected
        HttpResponse<String> dupResp = post("/api/auth/register", null, null,
                """
                        {"name":"Alice 2","email":"alice@test.com","biometricTemplate":"BIO_ALICE_2"}
                        """);
        assertEquals(409, dupResp.statusCode());

        // 3. Invalid biometric login fails with 401
        HttpResponse<String> badLogin = post("/api/auth/login", null, null,
                """
                        {"identifier":"alice@test.com","biometricTemplate":"WRONG_BIO"}
                        """);
        assertEquals(401, badLogin.statusCode());

        // 4. Valid login by user ID succeeds
        HttpResponse<String> idLogin = post("/api/auth/login", null, null,
                "{\"identifier\":\"" + aliceId + "\",\"biometricTemplate\":\"BIO_ALICE\"}");
        assertEquals(200, idLogin.statusCode());

        // 5. Link two accounts (SBI and HDFC)
        HttpResponse<String> sbiResp = post("/api/accounts", aliceToken, null,
                """
                        {"bankName":"SBI","accountHolder":"Alice","last4Digits":"1111","initialBalance":5000.00,"upiPin":"1234"}
                        """);
        assertEquals(201, sbiResp.statusCode());
        int sbiId = JsonParser.parseString(sbiResp.body()).getAsJsonObject().get("accountId").getAsInt();
        assertFalse(sbiResp.body().contains("1234"));

        HttpResponse<String> hdfcResp = post("/api/accounts", aliceToken, null,
                """
                        {"bankName":"HDFC Bank","accountHolder":"Alice","last4Digits":"2222","initialBalance":1000.00,"upiPin":"5678"}
                        """);
        assertEquals(201, hdfcResp.statusCode());
        int hdfcId = JsonParser.parseString(hdfcResp.body()).getAsJsonObject().get("accountId").getAsInt();

        // 6. Missing Idempotency-Key rejected
        HttpResponse<String> noKey = post("/api/payments", aliceToken, null,
                "{\"accountId\":" + sbiId + ",\"amount\":500.00,\"biometricTemplate\":\"BIO_ALICE\",\"upiPin\":\"1234\"}");
        assertEquals(400, noKey.statusCode());

        // 7. Valid payment + duplicate replay check
        String key = UUID.randomUUID().toString();
        String payPayload = "{\"accountId\":" + sbiId
                + ",\"amount\":1500.00,\"biometricTemplate\":\"BIO_ALICE\",\"upiPin\":\"1234\"}";
        HttpResponse<String> pay1 = post("/api/payments", aliceToken, key, payPayload);
        assertEquals(200, pay1.statusCode());
        JsonObject pay1Json = JsonParser.parseString(pay1.body()).getAsJsonObject();
        assertEquals("SUCCESS", pay1Json.get("status").getAsString());
        assertEquals(new BigDecimal("3500.00"), pay1Json.get("remainingBalance").getAsBigDecimal());

        HttpResponse<String> payReplay = post("/api/payments", aliceToken, key, payPayload);
        assertEquals(200, payReplay.statusCode());
        assertEquals("true", payReplay.headers().firstValue("X-Idempotency-Replay").orElse(""));
        assertEquals(pay1Json.get("txnId").getAsInt(),
                JsonParser.parseString(payReplay.body()).getAsJsonObject().get("txnId").getAsInt());

        // Confirm balance was deducted ONLY ONCE
        HttpResponse<String> sbiCheck = get("/api/accounts/" + sbiId, aliceToken);
        assertEquals(200, sbiCheck.statusCode());
        assertEquals(new BigDecimal("3500.00"),
                JsonParser.parseString(sbiCheck.body()).getAsJsonObject().get("balance").getAsBigDecimal());

        // 8. Wrong UPI PIN fails without deducting balance
        HttpResponse<String> badPin = post("/api/payments", aliceToken, UUID.randomUUID().toString(),
                "{\"accountId\":" + hdfcId + ",\"amount\":100.00,\"biometricTemplate\":\"BIO_ALICE\",\"upiPin\":\"9999\"}");
        assertEquals(422, badPin.statusCode());
        assertEquals("INVALID_UPI_PIN",
                JsonParser.parseString(badPin.body()).getAsJsonObject().get("failureReason").getAsString());

        // 9. Insert known CLI audit placeholder (INVALID_BIOMETRIC, 0.01) directly and verify classification
        try (Connection conn = connectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO transactions (user_id, account_id, amount, status, failure_reason) VALUES (?, NULL, 0.01, 'FAILED', 'INVALID_BIOMETRIC')")) {
            ps.setInt(1, aliceId);
            ps.executeUpdate();
        }

        // 10. Dashboard summary & transaction history checks
        HttpResponse<String> summaryResp = get("/api/dashboard/summary", aliceToken);
        assertEquals(200, summaryResp.statusCode());
        JsonObject summary = JsonParser.parseString(summaryResp.body()).getAsJsonObject();
        assertEquals(2, summary.get("linkedAccountCount").getAsInt());
        assertEquals(new BigDecimal("4500.00"), summary.get("totalBalance").getAsBigDecimal());
        assertEquals(1, summary.get("successfulTransactionCount").getAsInt());
        assertEquals(1, summary.get("failedTransactionCount").getAsInt());
        assertEquals(1, summary.get("auditAttemptCount").getAsInt());
        assertEquals(new BigDecimal("1500.00"), summary.get("totalSpending").getAsBigDecimal());

        HttpResponse<String> txnResp = get("/api/transactions", aliceToken);
        assertEquals(200, txnResp.statusCode());
        JsonArray txns = JsonParser.parseString(txnResp.body()).getAsJsonArray();
        assertEquals(3, txns.size());
        long auditFlagged = txns.asList().stream()
                .filter(e -> e.getAsJsonObject().get("isAuditPlaceholder").getAsBoolean())
                .count();
        assertEquals(1, auditFlagged);

        // 11. Cross-user ownership check
        HttpResponse<String> bobReg = post("/api/auth/register", null, null,
                """
                        {"name":"Bob","email":"bob@test.com","biometricTemplate":"BIO_BOB"}
                        """);
        String bobToken = JsonParser.parseString(bobReg.body()).getAsJsonObject().get("token").getAsString();
        HttpResponse<String> bobTriesAlice = get("/api/accounts/" + sbiId, bobToken);
        assertEquals(404, bobTriesAlice.statusCode());

        // 12. Logout revokes token
        HttpResponse<String> logoutResp = post("/api/auth/logout", aliceToken, null, "");
        assertEquals(200, logoutResp.statusCode());
        HttpResponse<String> afterLogout = get("/api/profile", aliceToken);
        assertEquals(401, afterLogout.statusCode());
    }

    @Test
    void sessionManagerExpiresTokens() throws Exception {
        SessionManager shortManager = new SessionManager(Duration.ofMillis(40));
        SessionManager.SessionInfo info = shortManager.createSession(7);
        assertNotNull(shortManager.validateAndGetUserId(info.token()));
        Thread.sleep(70);
        assertEquals(null, shortManager.validateAndGetUserId(info.token()));
    }

    private HttpResponse<String> post(String path, String bearerToken, String idempotencyKey, String body)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (bearerToken != null) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }
        if (idempotencyKey != null) {
            builder.header("Idempotency-Key", idempotencyKey);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String bearerToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path)).GET();
        if (bearerToken != null) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
