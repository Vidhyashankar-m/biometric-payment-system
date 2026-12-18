# Phone-Free & Card-Free Multi-Bank Payment System Using Biometric Authentication

> **Educational Simulation Notice:** This is a final-year portfolio backend project built with **Java 17, Core Java, JDBC, Maven, and MySQL 8+**. It **simulates** biometric template verification, bank account linking, UPI PIN verification, and payment processing. It does **not** perform real fingerprint scanning, does **not** connect to real banks or NPCI/UPI infrastructure, and does **not** transfer real money.

---

## 1. Project Title

**Phone-Free & Card-Free Multi-Bank Payment System Using Biometric Authentication**

## 2. Abstract

This project demonstrates a layered Java backend architecture that enables customers to authenticate with a simulated biometric template, choose one of multiple linked bank accounts, verify a simulated UPI PIN, and complete digital payments **without carrying a mobile phone, wallet, or physical payment card**. All monetary updates execute inside ACID-compliant JDBC transactions with row-level locking (`SELECT ... FOR UPDATE`), salted password/template hashing, prepared statements, and full audit logging of both successful and failed payment attempts.

## 3. Problem Statement

Modern digital payments depend heavily on smartphones, UPI apps, or physical debit/credit cards. Payments fail whenever a customer:

- Forgets their mobile phone at home.
- Has a dead smartphone battery.
- Leaves their wallet behind.
- Forgets their physical debit or credit card.
- Wants a quick checkout without pulling out a phone or card.

## 4. Proposed Solution

Customers enroll a simulated biometric identity once and link multiple simulated bank accounts (e.g., SBI, HDFC Bank, ICICI Bank, Axis Bank) to that identity. At checkout:

1. Customer provides their simulated biometric scan.
2. System verifies the registered biometric hash.
3. System retrieves and displays the customer's linked bank accounts.
4. Customer selects the desired bank account.
5. Customer enters the payment amount and simulated UPI PIN.
6. System verifies the UPI PIN and checks available balance under a row lock.
7. If valid, the balance is deducted and a `SUCCESS` transaction is committed atomically.
8. If any check fails, no money is deducted and a `FAILED` transaction record is committed with a structured failure reason.

## 5. Project Objectives

- Demonstrate a phone-free, card-free multi-bank payment workflow.
- Build a clean, framework-free Core Java + JDBC + MySQL backend.
- Apply object-oriented design principles (encapsulation, abstraction, polymorphism, separation of concerns).
- Secure authentication secrets using cryptographic salts, constant-time comparison, SHA-256 (educational biometric simulation), and PBKDF2WithHmacSHA256 (UPI PIN hashing).
- Guarantee ACID consistency and concurrency safety with JDBC transactions and `SELECT ... FOR UPDATE`.
- Provide comprehensive JUnit 5 unit and integration tests.

## 6. Features

- **User Registration & Biometric Enrollment** with duplicate-email handling and unique per-user salts.
- **Multi-Bank Account Linking** supporting multiple simulated banks per user, masked account numbers (`XXXX-1234`), and per-account salted UPI PIN hashes.
- **Account Listing & Balance Inquiry** with strict account-ownership checks.
- **Biometric Payment Checkout** with step-by-step authentication, account selection, PIN verification, balance validation, and atomic deduction.
- **Concurrency Safety** preventing negative balances under simultaneous payment requests.
- **Audit Transaction History** preserving both `SUCCESS` and `FAILED` payment attempts (`INVALID_BIOMETRIC`, `INVALID_UPI_PIN`, `INSUFFICIENT_BALANCE`, `ACCOUNT_NOT_FOUND`, `SYSTEM_ERROR`).
- **Interactive CLI** with robust input validation and safe handling of sensitive inputs (`Console.readPassword` when available).

## 7. Technologies Used

| Technology | Purpose |
|---|---|
| Java 17 | Core backend language |
| Core Java (OOP, BigDecimal, Logging) | Business logic, exact monetary math, structured logging |
| Maven | Build, dependency management, test & run automation |
| JDBC | Direct SQL connectivity, prepared statements, transactions |
| MySQL 8+ | Relational persistence (`InnoDB`, foreign keys, `CHECK` constraints) |
| SHA-256 + SecureRandom | Educational salted biometric template hashing |
| PBKDF2WithHmacSHA256 + SecureRandom | Salted UPI PIN hashing (100,000 iterations, 256-bit key) |
| JUnit 5 | Unit and integration testing |
| H2 (test scope only) | Isolated in-memory SQL DB for automated `mvn test` execution |

No Spring Boot, Hibernate, JPA, or ORM frameworks are used.

## 8. Project Architecture

The application follows a strict layered architecture:

1. **Presentation Layer (`Main`)**: Menu-driven CLI, input validation prompts, formatted console tables.
2. **Service Layer (`UserService`, `BankAccountService`, `BiometricPaymentService`, `PaymentProcessor`)**: Business rules, ownership checks, ACID payment workflow, audit logging.
3. **Security Layer (`BiometricHasher`, `PinHasher`)**: Random salt generation, hashing, constant-time verification.
4. **Validation Utility (`InputValidator`)**: Reusable validation for names, emails, IDs, amounts, last 4 digits, biometrics, and PINs.
5. **Configuration / JDBC Layer (`DBConnection`)**: Externalized `config.properties` loader and JDBC `ConnectionFactory`.
6. **Database Layer (MySQL 8+ InnoDB)**: Relational tables, foreign keys, `CHECK` constraints, and indexes.

## 9. Architecture Diagram

```text
+-----------------------------------+
|      CLI / User Interface         |
|            (Main.java)            |
+-----------------+-----------------+
                  |
                  v
+-----------------------------------+
|           Service Layer           |
|  - UserService                    |
|  - BankAccountService             |
|  - BiometricPaymentService        |
|    (implements PaymentProcessor)  |
+-----------------+-----------------+
                  |
        +---------+---------+
        v                   v
+---------------+   +---------------+
| Security Layer|   | Validation    |
|BiometricHasher|   | InputValidator|
|PinHasher      |   +---------------+
+-------+-------+
        |
        v
+-----------------------------------+
|  JDBC / Connection Layer          |
|  (DBConnection + PreparedStmt)    |
+-----------------+-----------------+
                  |
                  v
+-----------------------------------+
|          MySQL 8+ Database        |
|      (biometric_payment_db)       |
|  users | bank_accounts | txns     |
+-----------------------------------+
```

## 10. Folder Structure

```text
biometric-payment-system/
├── pom.xml
├── .gitignore
├── README.md
├── sql/
│   └── schema.sql
└── src/
    ├── main/
    │   ├── resources/
    │   │   └── config.properties.example
    │   └── java/com/biometricpay/
    │       ├── Main.java
    │       ├── config/
    │       │   └── DBConnection.java
    │       ├── exception/
    │       │   └── PaymentException.java
    │       ├── model/
    │       │   ├── User.java
    │       │   ├── BankAccount.java
    │       │   └── Transaction.java
    │       ├── security/
    │       │   ├── BiometricHasher.java
    │       │   └── PinHasher.java
    │       ├── service/
    │       │   ├── PaymentProcessor.java
    │       │   ├── BiometricPaymentService.java
    │       │   ├── UserService.java
    │       │   └── BankAccountService.java
    │       └── util/
    │           └── InputValidator.java
    └── test/
        └── java/com/biometricpay/
            ├── security/
            │   ├── BiometricHasherTest.java
            │   └── PinHasherTest.java
            └── service/
                └── BiometricPaymentServiceTest.java
```

## 11. Database Schema

Database name: `biometric_payment_db` (`sql/schema.sql`, `ENGINE=InnoDB`).

### `users`
| Column | Type | Constraints |
|---|---|---|
| `user_id` | `INT` | `AUTO_INCREMENT PRIMARY KEY` |
| `name` | `VARCHAR(100)` | `NOT NULL` |
| `email` | `VARCHAR(150)` | `UNIQUE, NOT NULL` |
| `biometric_salt` | `VARCHAR(64)` | `NOT NULL` |
| `biometric_hash` | `VARCHAR(255)` | `NOT NULL` |
| `created_at` | `TIMESTAMP` | `DEFAULT CURRENT_TIMESTAMP` |

### `bank_accounts`
| Column | Type | Constraints |
|---|---|---|
| `account_id` | `INT` | `AUTO_INCREMENT PRIMARY KEY` |
| `user_id` | `INT` | `NOT NULL, FOREIGN KEY -> users(user_id)` |
| `bank_name` | `VARCHAR(100)` | `NOT NULL` |
| `account_holder` | `VARCHAR(100)` | `NOT NULL` |
| `account_number_last4` | `CHAR(4)` | `NOT NULL, CHECK (^[0-9]{4}$)` |
| `account_balance` | `DECIMAL(10,2)` | `NOT NULL, DEFAULT 0.00, CHECK (>= 0.00)` |
| `upi_pin_salt` | `VARCHAR(64)` | `NOT NULL` |
| `upi_pin_hash` | `VARCHAR(255)` | `NOT NULL` |
| `created_at` | `TIMESTAMP` | `DEFAULT CURRENT_TIMESTAMP` |

### `transactions`
| Column | Type | Constraints |
|---|---|---|
| `txn_id` | `INT` | `AUTO_INCREMENT PRIMARY KEY` |
| `user_id` | `INT` | `NULL, FOREIGN KEY -> users(user_id) ON DELETE SET NULL` |
| `account_id` | `INT` | `NULL, FOREIGN KEY -> bank_accounts(account_id) ON DELETE SET NULL` |
| `amount` | `DECIMAL(10,2)` | `NOT NULL, CHECK (> 0.00)` |
| `status` | `VARCHAR(20)` | `NOT NULL, CHECK IN ('SUCCESS', 'FAILED')` |
| `failure_reason` | `VARCHAR(100)` | `NULL, CHECK valid enum values & status consistency` |
| `txn_time` | `TIMESTAMP` | `DEFAULT CURRENT_TIMESTAMP` |

Indexes are defined on `bank_accounts(user_id)`, `transactions(user_id, txn_time)`, `transactions(account_id, txn_time)`, and `transactions(status)`.

## 12. Database Relationships

- **One-to-Many (`users` -> `bank_accounts`)**: One registered user can link multiple simulated bank accounts (`ON DELETE RESTRICT`).
- **One-to-Many (`users` -> `transactions`)**: Transaction history persists even if a user reference becomes `NULL` (`ON DELETE SET NULL`).
- **One-to-Many (`bank_accounts` -> `transactions`)**: Nullable `account_id` preserves audit logs for failed attempts where the account was unknown or not yet owned/resolved (`ON DELETE SET NULL`).

## 13. User Registration Workflow

1. Customer enters full name, email, and simulated biometric template ID.
2. `InputValidator` checks format and length.
3. `UserService` checks email uniqueness in MySQL.
4. `BiometricHasher` generates a unique 16-byte random salt and computes the Base64-encoded salted SHA-256 hash.
5. `users` row is inserted with a `PreparedStatement` using `Statement.RETURN_GENERATED_KEYS`.
6. Generated `user_id` is returned; salt and hash are never displayed.

## 14. Multiple Bank Account Workflow

1. Customer provides `user_id`, bank name (e.g., SBI, HDFC Bank, ICICI Bank, Axis Bank), account holder name, last 4 digits, initial balance, and a 4-to-6-digit simulated UPI PIN.
2. `BankAccountService` verifies the user exists and validates all fields (exact `BigDecimal` balance >= `0.00`).
3. `PinHasher` generates a unique random salt and hashes the PIN with PBKDF2WithHmacSHA256.
4. Account is inserted into `bank_accounts` linked to `user_id`.
5. Queries returning account listings intentionally exclude `upi_pin_salt` and `upi_pin_hash`.

## 15. Biometric Authentication Workflow

1. Customer enters `user_id` and simulated biometric scan.
2. System fetches `biometric_salt` and `biometric_hash` for that `user_id`.
3. `BiometricHasher.verifyBiometric(...)` recomputes the salted SHA-256 digest and compares using `MessageDigest.isEqual(...)` (constant-time).
4. If verification fails, linked bank accounts are **not** shown and a `FAILED / INVALID_BIOMETRIC` audit record is committed.

## 16. UPI PIN Verification

- Uses `PBKDF2WithHmacSHA256` with 16-byte `SecureRandom` salt, 100,000 iterations, and 256-bit derived key.
- Validates numeric format (`4` to `6` digits).
- Clears temporary `char[]` and calls `PBEKeySpec.clearPassword()` in a `finally` block.
- Compares derived bytes using `MessageDigest.isEqual(...)`.
- Plain-text UPI PINs are never stored, printed, or logged.

## 17. Payment Processing Workflow

```text
USER REGISTRATION -> BIOMETRIC ENROLLMENT -> LINK MULTIPLE BANK ACCOUNTS
        -> CHECKOUT -> BIOMETRIC AUTH -> SELECT BANK ACCOUNT
        -> ENTER AMOUNT -> VERIFY UPI PIN -> CHECK BALANCE (FOR UPDATE)
        -> DEDUCT BALANCE + RECORD TRANSACTION (SINGLE COMMIT) -> SUCCESS
```

If biometric verification, account ownership, PIN verification, or balance check fails, no balance is deducted and a `FAILED` transaction record is committed immediately.

## 18. JDBC Implementation

- `PreparedStatement` is used for every parameterized SQL query — zero string concatenation with user input.
- `try-with-resources` manages every `Connection`, `PreparedStatement`, and `ResultSet`.
- `BigDecimal` is used for all `DECIMAL(10,2)` columns (never `float` or `double`).
- `DBConnection` loads database URL, username, and password from `config.properties` (excluded from Git via `.gitignore`).

## 19. ACID Transaction Management

- **Atomicity**: Balance deduction (`UPDATE bank_accounts`) and transaction insertion (`INSERT INTO transactions`) run inside one transaction with `autoCommit = false`. If either fails, `conn.rollback()` restores the previous balance.
- **Consistency**: Database `CHECK` constraints (`account_balance >= 0.00`, `amount > 0.00`, valid status/reason pairs) and foreign keys enforce domain invariants.
- **Isolation**: `SELECT ... FROM bank_accounts WHERE account_id = ? FOR UPDATE` locks the selected account row until commit/rollback, preventing race conditions and double-spending across concurrent threads.
- **Durability**: Committed changes persist in InnoDB; `SYSTEM_ERROR` audit records are written inside a separate post-rollback transaction boundary so failed payment logs remain intact.

## 20. OOP Concepts

- **Encapsulation**: Private fields with constructors/getters/setters in `User`, `BankAccount`, and `Transaction`. Sensitive fields are omitted from `toString()`.
- **Abstraction**: `PaymentProcessor` interface defines the payment contract.
- **Polymorphism**: `BiometricPaymentService` implements `PaymentProcessor`, invoked via the interface reference in `Main`.
- **Separation of Concerns**: Distinct packages for `config`, `model`, `security`, `service`, `exception`, and `util`.

## 21. Security Features

- Unique `SecureRandom` salts per user (biometric) and per bank account (UPI PIN).
- Constant-time digest comparison via `MessageDigest.isEqual`.
- Password `char[]` clearing in `PinHasher`.
- Prepared statements everywhere (SQL injection prevention).
- Strict ownership validation on account lookups, balance checks, and payments.
- Sensitive data (raw biometric input, UPI PIN, DB password) excluded from logs and console output.
- **Educational Limitation:** Salted SHA-256 is used only to demonstrate hashing concepts on synthetic biometric identifiers. Real biometric systems require hardware-backed biometric matching, cancelable templates/fuzzy extractors, liveness detection, encryption at rest, and compliance with privacy regulations.

## 22. Error Handling

- Custom `PaymentException` with optional `errorCode`.
- Graceful handling of duplicate emails, invalid inputs, non-existent users/accounts, ownership violations, invalid PINs, insufficient balances, SQL errors, unexpected runtime errors, and EOF on stdin.
- `java.util.logging.Logger` records operational events without logging secrets.

## 23. Installation Requirements

- **JDK 17+**
- **Apache Maven 3.8+**
- **MySQL 8.0+** (required for running the live CLI app; automated unit/integration tests use isolated H2 in-memory DB)

## 24. MySQL Setup

1. Ensure MySQL 8+ server is running.
2. Execute the schema script:
   ```bash
   mysql -u root -p < sql/schema.sql
   ```
3. Copy the example configuration file:
   ```bash
   cp src/main/resources/config.properties.example src/main/resources/config.properties
   ```
   (On Windows PowerShell: `Copy-Item src/main/resources/config.properties.example src/main/resources/config.properties`)
4. Edit `src/main/resources/config.properties` with your MySQL credentials (`config.properties` is ignored by Git).

## 25. Maven Setup

Verify Java and Maven:

```bash
java -version
mvn -version
```

Maven downloads `mysql-connector-j`, `junit-jupiter`, and test-scoped `h2` automatically.

## 26. Execution Instructions

```bash
cd biometric-payment-system
mvn clean compile
mvn exec:java
```

## 27. Sample Console Output

```text
========================================
    BIOMETRIC PAYMENT SYSTEM
========================================

1. Register New User
2. Link Bank Account
3. View Linked Bank Accounts
4. Process Biometric Payment
5. Check Bank Account Balance
6. View Transaction History
7. Exit

========================================
Enter your choice (1-7): 4

--- Process Biometric Payment (Phone-Free & Card-Free) ---
Enter User ID: 1
Provide simulated biometric scan:

Biometric authentication successful!

Select a linked bank account:
+------------+----------------------+----------------------+---------------+------------------+
| Account ID | Bank                 | Account Holder       | Last 4 Digits |          Balance |
+------------+----------------------+----------------------+---------------+------------------+
| 1          | SBI                  | Alice Sharma         | 1234          |      Rs. 5000.00 |
| 2          | HDFC Bank            | Alice Sharma         | 5678          |      Rs. 2500.00 |
+------------+----------------------+----------------------+---------------+------------------+
Enter Account ID to pay from: 1
Enter payment amount (Rs.): 1250.50
Enter simulated UPI PIN (4-6 digits):

SUCCESS | Transaction ID: 1 | Bank: SBI (XXXX-1234) | Amount Paid: Rs. 1250.50 | Remaining Balance: Rs. 3749.50
```

## 28. Testing Instructions

Run all JUnit 5 unit and integration tests:

```bash
mvn test
```

Test suites:
- **`BiometricHasherTest`**: Salt generation, uniqueness, determinism, positive/negative verification, invalid/malformed Base64 handling.
- **`PinHasherTest`**: Salt generation, 4-digit & 6-digit PIN verification, wrong PIN rejection, unique salts, invalid PIN/salt rejection.
- **`BiometricPaymentServiceTest`**: Uses an isolated in-memory H2 database (MySQL mode) to verify biometric auth, duplicate email handling, valid/invalid PIN, insufficient balance, multi-bank selection, ownership violation, non-existent user/account, zero/negative/invalid-scale amounts, SQL failure rollback with `SYSTEM_ERROR` logging, and 5-thread concurrent payment safety.

**Note on MySQL verification:** The automated `mvn test` suite intentionally uses H2 so it runs safely without external credentials or modifying any live database. To verify against MySQL 8+, execute `sql/schema.sql`, configure `src/main/resources/config.properties`, and run `mvn exec:java`.

## 29. Limitations

- Biometric input is a simulated template string rather than a real fingerprint/iris sensor capture.
- Bank accounts, balances, and UPI PINs are simulated locally in MySQL.
- SHA-256 hashing is unsuitable for real biometric template matching (no fuzzy matching or liveness detection).
- CLI-based interface without a REST API or merchant POS terminal UI.
- Single-currency simulation (`Rs.` / `DECIMAL(10,2)`).

## 30. Future Enhancements

- Integrate a certified hardware biometric SDK (e.g., FBI/STQC-compliant fingerprint scanner) with liveness detection and fuzzy template matching.
- Expose authenticated REST APIs (with TLS, rate limiting, and audit trails) for POS terminals and merchant checkout devices.
- Implement authorized payment gateway / UPI-compliant tokenization protocols with partner banks.
- Add account lockout / velocity limits after repeated failed biometric or PIN attempts.
- Add merchant settlement accounts and double-entry ledger tables.


---

## 31. Full-Stack Web Interface (REST API + React Frontend)

In addition to the preserved CLI application (`com.biometricpay.Main`), the project now includes a lightweight Java 17 REST API adapter (`com.biometricpay.api.ApiServer`) and a React + TypeScript + Tailwind CSS v3.4 fintech frontend (`frontend/`).

### Additional Tech Stack
- **REST API Adapter:** Java 17 built-in `com.sun.net.httpserver.HttpServer` + Gson `2.11.0` (no Spring Boot, Hibernate, or JPA).
- **Frontend:** React 18, Vite 6, TypeScript 5, Tailwind CSS 3.4, Framer Motion, Lucide React, React Router 6, Axios, Recharts, React Hook Form, Zod.

### Starting the Backend & Frontend

#### Terminal 1 — Start Java REST API (`127.0.0.1:8080`)
PowerShell (quote `-Dexec.mainClass` so PowerShell does not split on the dot):
```powershell
cd biometric-payment-system
mvn clean compile
mvn exec:java '-Dexec.mainClass=com.biometricpay.api.ApiServer'
```

Command Prompt (`cmd.exe`):
```bat
cd /d biometric-payment-system
mvn clean compile
mvn exec:java -Dexec.mainClass=com.biometricpay.api.ApiServer
```
Verify: open `http://127.0.0.1:8080/api/health` (returns `status: "UP"`, `databaseConnected: true`).

#### Terminal 2 — Start React Frontend (`frontend/`)
```powershell
cd biometric-payment-system/frontend
Copy-Item .env.example .env
npm install
npm run dev
```
By default Vite runs on `http://localhost:5173` (or the next free port, such as `http://localhost:5174/`, if `5173` is already occupied by another local app) and proxies `/api` requests to `http://127.0.0.1:8080`.

#### Original CLI Application (Unchanged)
```powershell
cd biometric-payment-system
mvn exec:java
```

### Environment Variables (`frontend/.env.example`)
```env
VITE_API_BASE_URL=/api
```

### REST API Endpoints

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/api/health` | Public | API status and MySQL connectivity (no credentials exposed) |
| `POST` | `/api/auth/register` | Public | Registers user via `UserService`, returns opaque session token |
| `POST` | `/api/auth/login` | Public | Verifies email or User ID + simulated biometric hash, returns token |
| `POST` | `/api/auth/logout` | Optional Bearer | Revokes session token immediately |
| `GET` | `/api/profile` | Bearer | Safe user profile, enrollment status, linked account count |
| `GET` | `/api/accounts` | Bearer | Lists authenticated user's linked bank accounts |
| `POST` | `/api/accounts` | Bearer | Links simulated bank account via `BankAccountService` |
| `GET` | `/api/accounts/{id}` | Bearer | Returns single account after ownership check (`404` otherwise) |
| `POST` | `/api/payments` | Bearer + `Idempotency-Key` | Authoritative payment processing via `BiometricPaymentService.processPayment(...)` |
| `GET` | `/api/transactions` | Bearer | Full audit history with `isAuditPlaceholder` classification |
| `GET` | `/api/dashboard/summary` | Bearer | Live MySQL aggregates, recent activity, monthly/bank chart data |

### Key Frontend Security & Schema Notes
- **Session management:** Opaque 256-bit `SecureRandom` tokens stored in server memory (`ConcurrentHashMap`, 30-minute TTL) and `sessionStorage` only on the client. Cleared on logout or `401`.
- **No raw secrets in browser storage:** Biometric inputs and UPI PINs exist strictly in transient React component memory during form submission and are cleared immediately afterward.
- **Duplicate payment protection:** Each checkout attempt sends a fresh UUID `Idempotency-Key`. Because the existing MySQL schema does not contain an idempotency column, the backend idempotency store is in-memory (does not survive server restarts). Row locking (`SELECT ... FOR UPDATE`) protects against overdrafts in MySQL.
- **Schema alignment:** No silent schema changes were made. Only the last 4 digits of account numbers are collected (`account_number_last4 CHAR(4)`). Optional payment notes are clearly labeled *Receipt only — not stored in the database*. Known CLI biometric audit placeholder rows (`failure_reason = INVALID_BIOMETRIC` and `amount = 0.01`) are flagged `isAuditPlaceholder: true` and rendered as **Auth Audit Attempt — No Charge**.

### Two-Minute College Review Demo Script
1. Open the Landing Page (`/`) and highlight the architecture and simulation disclaimer.
2. Click **Get Started** (`/register`), enter name, email, and a simulated fingerprint ID, run the animated scan preview, and register into MySQL.
3. From **Dashboard** (`/dashboard`), click **Link Bank Account** (`/accounts/link`) and add two simulated accounts (e.g., `SBI` and `HDFC Bank`).
4. Open **My Accounts** (`/accounts`) to show masked numbers (`XXXX XXXX 4582`) and zero exposed PINs/hashes.
5. Open **Make Payment** (`/pay`), complete Steps 1–4 (scan input, select bank, amount, UPI PIN), submit, and watch the processing animation resolve from the real Java + MySQL transaction.
6. Show the updated balance on **My Accounts**, download the `.txt` receipt, and open **Transactions** (`/transactions`) to show both `SUCCESS` and declined attempts.
7. Optionally open MySQL Workbench and run `SELECT * FROM users; SELECT * FROM bank_accounts; SELECT * FROM transactions;` to confirm hashed credentials and persisted rows.
