package com.biometricpay.api;

import com.biometricpay.api.ApiDtos.*;
import com.biometricpay.config.DBConnection;
import com.biometricpay.config.DBConnection.ConnectionFactory;
import com.biometricpay.exception.PaymentException;
import com.biometricpay.model.BankAccount;
import com.biometricpay.model.Transaction;
import com.biometricpay.model.User;
import com.biometricpay.service.BankAccountService;
import com.biometricpay.service.BiometricPaymentService;
import com.biometricpay.service.PaymentProcessor;
import com.biometricpay.service.UserService;
import com.biometricpay.util.InputValidator;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight embedded REST API adapter built on Java 17's {@link HttpServer}.
 *
 * <p>Delegates all business logic, biometric hashing, UPI PIN verification, ownership
 * validation, and ACID transaction handling directly to the existing Java services
 * ({@link UserService}, {@link BankAccountService}, {@link BiometricPaymentService}).</p>
 *
 * <p>Bound to {@code 127.0.0.1:8080} by default for local frontend development.</p>
 */
public class ApiServer {

    private static final Logger LOGGER = Logger.getLogger(ApiServer.class.getName());

    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int DEFAULT_PORT = 8080;
    private static final int MAX_BODY_BYTES = 64 * 1024;
    private static final int THREAD_POOL_SIZE = 16;

    private static final BigDecimal AUDIT_PLACEHOLDER_AMOUNT = new BigDecimal("0.01");
    private static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    private static final Pattern ACCOUNT_ID_PATH_PATTERN = Pattern.compile("^/api/accounts/([0-9]+)$");
    private static final Pattern TXN_ID_PATTERN = Pattern.compile("Transaction ID:\\s*([0-9]+)");
    private static final Pattern FAILED_REASON_PATTERN = Pattern.compile("^FAILED \\[([A-Z_]+)]");

    private static final Set<String> ALLOWED_ORIGINS = Set.of(
            "http://localhost:5173",
            "http://127.0.0.1:5173"
    );

    private static final String SIMULATION_NOTICE =
            "Educational Simulation — Biometric authentication, UPI PINs, and bank accounts are simulated.";

    private final HttpServer server;
    private final ExecutorService executor;
    private final Gson gson;

    private final UserService userService;
    private final BankAccountService bankAccountService;
    private final BiometricPaymentService paymentService;
    private final PaymentProcessor paymentProcessor;
    private final AuthRepository authRepository;
    private final SessionManager sessionManager;
    private final IdempotencyStore idempotencyStore;

    public ApiServer() throws IOException {
        this(DEFAULT_HOST, DEFAULT_PORT, DBConnection::getConnection);
    }

    public ApiServer(String host, int port, ConnectionFactory connectionFactory) throws IOException {
        this.gson = new GsonBuilder().serializeNulls().create();
        this.userService = new UserService(connectionFactory);
        this.bankAccountService = new BankAccountService(connectionFactory);
        this.paymentService = new BiometricPaymentService(connectionFactory);
        this.paymentProcessor = this.paymentService;
        this.authRepository = new AuthRepository(connectionFactory);
        this.sessionManager = new SessionManager();
        this.idempotencyStore = new IdempotencyStore();

        this.server = HttpServer.create(new InetSocketAddress(host, port), 0);
        this.executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
        this.server.setExecutor(this.executor);

        this.server.createContext("/api/", this::handleRequest);
    }

    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                LOGGER.log(Level.WARNING, "Invalid port argument; falling back to {0}.", DEFAULT_PORT);
            }
        }

        ApiServer apiServer = new ApiServer(DEFAULT_HOST, port, DBConnection::getConnection);
        apiServer.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOGGER.info("Shutting down Biometric Payment REST API server...");
            apiServer.stop();
        }));

        System.out.println("========================================");
        System.out.println("  Biometric Payment REST API Started");
        System.out.println("  URL: http://" + DEFAULT_HOST + ":" + apiServer.getPort() + "/api/health");
        System.out.println("  " + SIMULATION_NOTICE);
        System.out.println("========================================");
    }

    public void start() {
        server.start();
        LOGGER.log(Level.INFO, "REST API listening on {0}:{1}",
                new Object[]{server.getAddress().getHostString(), server.getAddress().getPort()});
    }

    public void stop() {
        server.stop(1);
        executor.shutdownNow();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        applyCorsHeaders(exchange);

        String method = exchange.getRequestMethod().toUpperCase();
        String path = normalizePath(exchange.getRequestURI().getPath());

        if ("OPTIONS".equals(method)) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        try {
            if ("/api/health".equals(path) && "GET".equals(method)) {
                handleHealth(exchange);
            } else if ("/api/auth/register".equals(path) && "POST".equals(method)) {
                handleRegister(exchange);
            } else if ("/api/auth/login".equals(path) && "POST".equals(method)) {
                handleLogin(exchange);
            } else if ("/api/auth/logout".equals(path) && "POST".equals(method)) {
                handleLogout(exchange);
            } else if ("/api/profile".equals(path) && "GET".equals(method)) {
                handleProfile(exchange);
            } else if ("/api/accounts".equals(path) && "GET".equals(method)) {
                handleGetAccounts(exchange);
            } else if ("/api/accounts".equals(path) && "POST".equals(method)) {
                handleLinkAccount(exchange);
            } else if ("/api/payments".equals(path) && "POST".equals(method)) {
                handleProcessPayment(exchange);
            } else if ("/api/transactions".equals(path) && "GET".equals(method)) {
                handleGetTransactions(exchange);
            } else if ("/api/dashboard/summary".equals(path) && "GET".equals(method)) {
                handleDashboardSummary(exchange);
            } else {
                Matcher accountMatcher = ACCOUNT_ID_PATH_PATTERN.matcher(path);
                if (accountMatcher.matches() && "GET".equals(method)) {
                    int accountId = Integer.parseInt(accountMatcher.group(1));
                    handleGetSingleAccount(exchange, accountId);
                } else {
                    sendError(exchange, 404, "Endpoint not found.", "NOT_FOUND");
                }
            }
        } catch (PaymentException ex) {
            int status = mapPaymentExceptionStatus(ex);
            sendError(exchange, status, ex.getMessage(),
                    ex.getErrorCode() != null ? ex.getErrorCode() : "BAD_REQUEST");
        } catch (IllegalArgumentException | JsonParseException ex) {
            sendError(exchange, 400, "Invalid request payload.", "INVALID_REQUEST");
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Unhandled error processing API request for {0} {1}.",
                    new Object[]{method, path});
            sendError(exchange, 500, "An internal server error occurred.", "INTERNAL_ERROR");
        } finally {
            exchange.close();
        }
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        boolean dbConnected = authRepository.isDatabaseConnected();
        String status = dbConnected ? "UP" : "DEGRADED";
        sendJson(exchange, dbConnected ? 200 : 503,
                new HealthResponse(status, dbConnected, "biometric-payment-api", SIMULATION_NOTICE));
    }

    private void handleRegister(HttpExchange exchange) throws IOException {
        RegisterRequest req = readJsonBody(exchange, RegisterRequest.class);
        if (req == null) {
            sendError(exchange, 400, "Registration payload is required.", "INVALID_REQUEST");
            return;
        }

        int userId = userService.registerUser(req.name(), req.email(), req.biometricTemplate());
        User user = userService.getUserById(userId);
        SessionManager.SessionInfo session = sessionManager.createSession(userId);

        sendJson(exchange, 201, new AuthResponse(
                session.token(),
                session.expiresAt().toString(),
                toUserDto(user)
        ));
    }

    private void handleLogin(HttpExchange exchange) throws IOException {
        LoginRequest req = readJsonBody(exchange, LoginRequest.class);
        if (req == null || req.identifier() == null || req.identifier().isBlank()
                || req.biometricTemplate() == null || req.biometricTemplate().isBlank()) {
            sendError(exchange, 400, "Email/User ID and biometric input are required.", "INVALID_REQUEST");
            return;
        }

        User user = authRepository.findByIdentifier(req.identifier());
        if (user == null || !authRepository.verifyBiometric(user.getUserId(), req.biometricTemplate())) {
            sendError(exchange, 401, "Biometric authentication failed. Please check your credentials.",
                    BiometricPaymentService.REASON_INVALID_BIOMETRIC);
            return;
        }

        SessionManager.SessionInfo session = sessionManager.createSession(user.getUserId());
        sendJson(exchange, 200, new AuthResponse(
                session.token(),
                session.expiresAt().toString(),
                toUserDto(user)
        ));
    }

    private void handleLogout(HttpExchange exchange) throws IOException {
        String token = extractBearerToken(exchange);
        if (token != null) {
            sessionManager.revokeSession(token);
        }
        sendJson(exchange, 200, Map.of("message", "Logged out successfully."));
    }

    private void handleProfile(HttpExchange exchange) throws IOException {
        Integer userId = requireSessionUserId(exchange);
        if (userId == null) {
            return;
        }
        User user = userService.getUserById(userId);
        if (user == null) {
            sendError(exchange, 401, "Session is no longer valid.", "UNAUTHORIZED");
            return;
        }
        int accountCount = bankAccountService.getAccountsByUserId(userId).size();
        sendJson(exchange, 200, new ProfileResponse(toUserDto(user), accountCount, true, SIMULATION_NOTICE));
    }

    private void handleGetAccounts(HttpExchange exchange) throws IOException {
        Integer userId = requireSessionUserId(exchange);
        if (userId == null) {
            return;
        }
        List<AccountDto> accounts = bankAccountService.getAccountsByUserId(userId)
                .stream()
                .map(this::toAccountDto)
                .toList();
        sendJson(exchange, 200, accounts);
    }

    private void handleGetSingleAccount(HttpExchange exchange, int accountId) throws IOException {
        Integer userId = requireSessionUserId(exchange);
        if (userId == null) {
            return;
        }
        if (accountId <= 0) {
            sendError(exchange, 400, "Account ID must be positive.", "INVALID_REQUEST");
            return;
        }
        BankAccount account = bankAccountService.getAccountByIdAndUser(userId, accountId);
        if (account == null) {
            sendError(exchange, 404, "Bank account not found for your profile.",
                    BiometricPaymentService.REASON_ACCOUNT_NOT_FOUND);
            return;
        }
        sendJson(exchange, 200, toAccountDto(account));
    }

    private void handleLinkAccount(HttpExchange exchange) throws IOException {
        Integer userId = requireSessionUserId(exchange);
        if (userId == null) {
            return;
        }
        LinkAccountRequest req = readJsonBody(exchange, LinkAccountRequest.class);
        if (req == null) {
            sendError(exchange, 400, "Bank account details are required.", "INVALID_REQUEST");
            return;
        }
        BigDecimal initialBalance = req.initialBalance() != null ? req.initialBalance() : BigDecimal.ZERO;
        int accountId = bankAccountService.linkBankAccount(
                userId,
                req.bankName(),
                req.accountHolder(),
                req.last4Digits(),
                initialBalance,
                req.upiPin()
        );
        BankAccount created = bankAccountService.getAccountByIdAndUser(userId, accountId);
        sendJson(exchange, 201, toAccountDto(created));
    }

    private void handleProcessPayment(HttpExchange exchange) throws IOException {
        Integer userId = requireSessionUserId(exchange);
        if (userId == null) {
            return;
        }

        String idempotencyKey = exchange.getRequestHeaders().getFirst("Idempotency-Key");
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.trim().length() > 128) {
            sendError(exchange, 400,
                    "A valid Idempotency-Key header (1-128 characters) is required for payments.",
                    "MISSING_IDEMPOTENCY_KEY");
            return;
        }

        PaymentRequest req = readJsonBody(exchange, PaymentRequest.class);
        if (req == null || req.accountId() == null || req.amount() == null
                || req.biometricTemplate() == null || req.biometricTemplate().isBlank()) {
            sendError(exchange, 400,
                    "accountId, amount, and biometricTemplate are required.",
                    "INVALID_REQUEST");
            return;
        }

        // Validate format before reserving idempotency key so invalid requests can be corrected and retried.
        InputValidator.validatePositiveId(req.accountId(), "Account ID");
        BigDecimal normalizedAmount = InputValidator.validatePaymentAmount(req.amount());
        InputValidator.validateBiometricInput(req.biometricTemplate());

        IdempotencyStore.ReservationResult reservation = idempotencyStore.tryReserve(userId, idempotencyKey);
        if (reservation.status() == IdempotencyStore.Status.IN_PROGRESS) {
            sendError(exchange, 409,
                    "A payment with this Idempotency-Key is currently being processed.",
                    "DUPLICATE_IN_PROGRESS");
            return;
        }
        if (reservation.status() == IdempotencyStore.Status.REPLAY) {
            exchange.getResponseHeaders().set("X-Idempotency-Replay", "true");
            sendRawJson(exchange, reservation.replayStatusCode(), reservation.replayJsonBody());
            return;
        }

        try {
            // Authoritative verification & atomic balance deduction inside existing Java service.
            String rawResult = paymentProcessor.processPayment(
                    userId,
                    req.accountId(),
                    req.biometricTemplate(),
                    req.upiPin() != null ? req.upiPin() : "",
                    normalizedAmount
            );

            PaymentResultDto resultDto = buildPaymentResultDto(userId, req.accountId(), normalizedAmount, rawResult);
            int statusCode = "SUCCESS".equals(resultDto.status()) ? 200 : 422;
            String jsonBody = gson.toJson(resultDto);

            idempotencyStore.complete(userId, idempotencyKey, statusCode, jsonBody);
            sendRawJson(exchange, statusCode, jsonBody);

        } catch (PaymentException ex) {
            int statusCode = mapPaymentExceptionStatus(ex);
            if (BiometricPaymentService.REASON_SYSTEM_ERROR.equals(ex.getErrorCode())) {
                String jsonBody = gson.toJson(new PaymentResultDto(
                        BiometricPaymentService.STATUS_FAILED,
                        null,
                        BiometricPaymentService.REASON_SYSTEM_ERROR,
                        ex.getMessage(),
                        req.accountId(),
                        null,
                        null,
                        normalizedAmount,
                        null,
                        LocalDateTime.now().format(ISO_FORMATTER),
                        false
                ));
                idempotencyStore.complete(userId, idempotencyKey, statusCode, jsonBody);
                sendRawJson(exchange, statusCode, jsonBody);
            } else {
                idempotencyStore.release(userId, idempotencyKey);
                throw ex;
            }
        } catch (RuntimeException ex) {
            idempotencyStore.release(userId, idempotencyKey);
            throw ex;
        }
    }

    private void handleGetTransactions(HttpExchange exchange) throws IOException {
        Integer userId = requireSessionUserId(exchange);
        if (userId == null) {
            return;
        }
        List<TransactionDto> list = paymentService.getTransactionHistory(userId)
                .stream()
                .map(this::toTransactionDto)
                .toList();
        sendJson(exchange, 200, list);
    }

    private void handleDashboardSummary(HttpExchange exchange) throws IOException {
        Integer userId = requireSessionUserId(exchange);
        if (userId == null) {
            return;
        }
        User user = userService.getUserById(userId);
        if (user == null) {
            sendError(exchange, 401, "Session is no longer valid.", "UNAUTHORIZED");
            return;
        }

        List<BankAccount> rawAccounts = bankAccountService.getAccountsByUserId(userId);
        List<Transaction> rawTxns = paymentService.getTransactionHistory(userId);

        BigDecimal totalBalance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (BankAccount acc : rawAccounts) {
            if (acc.getAccountBalance() != null) {
                totalBalance = totalBalance.add(acc.getAccountBalance());
            }
        }

        int successCount = 0;
        int failedCount = 0;
        int auditCount = 0;
        BigDecimal totalSpending = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        Map<String, BigDecimal> monthlyAmounts = new TreeMap<>();
        Map<String, Integer> monthlyCounts = new TreeMap<>();
        Map<String, BigDecimal> bankAmounts = new TreeMap<>();
        Map<String, Integer> bankCounts = new TreeMap<>();

        List<TransactionDto> dtoList = new ArrayList<>(rawTxns.size());
        for (Transaction txn : rawTxns) {
            TransactionDto dto = toTransactionDto(txn);
            dtoList.add(dto);

            if (BiometricPaymentService.STATUS_SUCCESS.equals(txn.getStatus())) {
                successCount++;
                if (txn.getAmount() != null) {
                    totalSpending = totalSpending.add(txn.getAmount());
                    if (txn.getTxnTime() != null) {
                        String month = txn.getTxnTime().format(MONTH_FORMATTER);
                        monthlyAmounts.merge(month, txn.getAmount(), BigDecimal::add);
                        monthlyCounts.merge(month, 1, Integer::sum);
                    }
                    String bankLabel = txn.getBankName() != null ? txn.getBankName() : "Other";
                    bankAmounts.merge(bankLabel, txn.getAmount(), BigDecimal::add);
                    bankCounts.merge(bankLabel, 1, Integer::sum);
                }
            } else if (dto.isAuditPlaceholder()) {
                auditCount++;
            } else {
                failedCount++;
            }
        }

        List<MonthlySpendingPoint> monthlyPoints = monthlyAmounts.entrySet().stream()
                .map(e -> new MonthlySpendingPoint(
                        e.getKey(),
                        e.getValue().setScale(2, RoundingMode.HALF_UP),
                        monthlyCounts.getOrDefault(e.getKey(), 0)))
                .toList();

        List<BankSpendingPoint> bankPoints = bankAmounts.entrySet().stream()
                .map(e -> new BankSpendingPoint(
                        e.getKey(),
                        e.getValue().setScale(2, RoundingMode.HALF_UP),
                        bankCounts.getOrDefault(e.getKey(), 0)))
                .sorted(Comparator.comparing(BankSpendingPoint::amount).reversed())
                .toList();

        List<TransactionDto> recent = dtoList.size() > 6 ? dtoList.subList(0, 6) : dtoList;
        List<AccountDto> accounts = rawAccounts.stream().map(this::toAccountDto).toList();

        sendJson(exchange, 200, new DashboardSummaryDto(
                toUserDto(user),
                accounts.size(),
                totalBalance.setScale(2, RoundingMode.HALF_UP),
                successCount,
                failedCount,
                auditCount,
                totalSpending.setScale(2, RoundingMode.HALF_UP),
                accounts,
                recent,
                monthlyPoints,
                bankPoints
        ));
    }

    private PaymentResultDto buildPaymentResultDto(int userId, int accountId,
                                                     BigDecimal amount, String rawResult) {
        boolean success = rawResult != null && rawResult.startsWith(BiometricPaymentService.STATUS_SUCCESS);
        Integer txnId = extractTxnId(rawResult);
        String failureReason = null;
        if (!success && rawResult != null) {
            Matcher reasonMatcher = FAILED_REASON_PATTERN.matcher(rawResult);
            failureReason = reasonMatcher.find() ? reasonMatcher.group(1) : BiometricPaymentService.REASON_SYSTEM_ERROR;
        }

        BankAccount ownedAccount = bankAccountService.getAccountByIdAndUser(userId, accountId);
        String bankName = ownedAccount != null ? ownedAccount.getBankName() : null;
        String maskedAccount = ownedAccount != null ? ownedAccount.getMaskedAccountNumber() : null;
        BigDecimal remainingBalance = (success && ownedAccount != null) ? ownedAccount.getAccountBalance() : null;

        String txnTime = LocalDateTime.now().format(ISO_FORMATTER);
        if (txnId != null) {
            for (Transaction t : paymentService.getTransactionHistory(userId)) {
                if (t.getTxnId() == txnId) {
                    if (t.getTxnTime() != null) {
                        txnTime = t.getTxnTime().format(ISO_FORMATTER);
                    }
                    if (t.getBankName() != null) {
                        bankName = t.getBankName();
                    }
                    if (t.getAccountNumberLast4() != null) {
                        maskedAccount = "XXXX-" + t.getAccountNumberLast4();
                    }
                    break;
                }
            }
        }

        boolean auditPlaceholder = isAuditPlaceholder(failureReason, amount);
        return new PaymentResultDto(
                success ? BiometricPaymentService.STATUS_SUCCESS : BiometricPaymentService.STATUS_FAILED,
                txnId,
                failureReason,
                rawResult,
                ownedAccount != null ? ownedAccount.getAccountId() : null,
                bankName,
                maskedAccount,
                amount,
                remainingBalance,
                txnTime,
                auditPlaceholder
        );
    }

    private Integer extractTxnId(String rawResult) {
        if (rawResult == null) {
            return null;
        }
        Matcher matcher = TXN_ID_PATTERN.matcher(rawResult);
        if (matcher.find()) {
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private boolean isAuditPlaceholder(String failureReason, BigDecimal amount) {
        return BiometricPaymentService.REASON_INVALID_BIOMETRIC.equals(failureReason)
                && amount != null
                && amount.compareTo(AUDIT_PLACEHOLDER_AMOUNT) == 0;
    }

    private Integer requireSessionUserId(HttpExchange exchange) throws IOException {
        String token = extractBearerToken(exchange);
        Integer userId = sessionManager.validateAndGetUserId(token);
        if (userId == null) {
            sendError(exchange, 401, "Authentication required. Please log in again.", "UNAUTHORIZED");
            return null;
        }
        return userId;
    }

    private String extractBearerToken(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        String token = header.substring(7).trim();
        return token.isEmpty() ? null : token;
    }

    private UserDto toUserDto(User user) {
        return new UserDto(
                user.getUserId(),
                user.getName(),
                user.getEmail(),
                user.getCreatedAt() != null ? user.getCreatedAt().format(ISO_FORMATTER) : null
        );
    }

    private AccountDto toAccountDto(BankAccount account) {
        BigDecimal bal = account.getAccountBalance() != null
                ? account.getAccountBalance().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return new AccountDto(
                account.getAccountId(),
                account.getBankName(),
                account.getAccountHolder(),
                account.getAccountNumberLast4(),
                "XXXX XXXX " + account.getAccountNumberLast4(),
                bal,
                "ACTIVE",
                account.getCreatedAt() != null ? account.getCreatedAt().format(ISO_FORMATTER) : null
        );
    }

    private TransactionDto toTransactionDto(Transaction txn) {
        BigDecimal amt = txn.getAmount() != null
                ? txn.getAmount().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        String masked = txn.getAccountNumberLast4() != null
                ? "XXXX XXXX " + txn.getAccountNumberLast4()
                : null;
        boolean audit = isAuditPlaceholder(txn.getFailureReason(), amt);
        return new TransactionDto(
                txn.getTxnId(),
                txn.getAccountId(),
                txn.getBankName(),
                txn.getAccountNumberLast4(),
                masked,
                amt,
                txn.getStatus(),
                txn.getFailureReason(),
                txn.getTxnTime() != null ? txn.getTxnTime().format(ISO_FORMATTER) : null,
                audit
        );
    }

    private int mapPaymentExceptionStatus(PaymentException ex) {
        String code = ex.getErrorCode();
        String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
        if (BiometricPaymentService.REASON_SYSTEM_ERROR.equals(code) || msg.contains("database error")) {
            return 500;
        }
        if (msg.contains("already registered")) {
            return 409;
        }
        return 400;
    }

    private void applyCorsHeaders(HttpExchange exchange) {
        Headers headers = exchange.getResponseHeaders();
        String origin = exchange.getRequestHeaders().getFirst("Origin");
        if (origin != null && ALLOWED_ORIGINS.contains(origin)) {
            headers.set("Access-Control-Allow-Origin", origin);
            headers.set("Vary", "Origin");
        }
        headers.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type, Authorization, Idempotency-Key");
        headers.set("Access-Control-Expose-Headers", "X-Idempotency-Replay");
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Cache-Control", "no-store");
    }

    private <T> T readJsonBody(HttpExchange exchange, Class<T> type) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int total = 0;
            int read;
            while ((read = is.read(chunk)) != -1) {
                total += read;
                if (total > MAX_BODY_BYTES) {
                    throw new PaymentException("Request payload exceeds maximum allowed size.");
                }
                buffer.write(chunk, 0, read);
            }
            String body = buffer.toString(StandardCharsets.UTF_8);
            if (body.isBlank()) {
                return null;
            }
            return gson.fromJson(body, type);
        }
    }

    private void sendJson(HttpExchange exchange, int statusCode, Object payload) throws IOException {
        sendRawJson(exchange, statusCode, gson.toJson(payload));
    }

    private void sendError(HttpExchange exchange, int statusCode, String message, String code) throws IOException {
        sendJson(exchange, statusCode, new ErrorResponse(message, code));
    }

    private void sendRawJson(HttpExchange exchange, int statusCode, String jsonBody) throws IOException {
        byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String normalizePath(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        if (path.length() > 1 && path.endsWith("/")) {
            return path.substring(0, path.length() - 1);
        }
        return path;
    }
}
