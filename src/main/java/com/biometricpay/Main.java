package com.biometricpay;

import com.biometricpay.exception.PaymentException;
import com.biometricpay.model.BankAccount;
import com.biometricpay.model.Transaction;
import com.biometricpay.model.User;
import com.biometricpay.service.BankAccountService;
import com.biometricpay.service.BiometricPaymentService;
import com.biometricpay.service.PaymentProcessor;
import com.biometricpay.service.UserService;
import com.biometricpay.util.InputValidator;

import java.io.Console;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Interactive command-line interface for the Phone-Free & Card-Free
 * Multi-Bank Biometric Payment System (educational simulation).
 */
public class Main {

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Scanner scanner;
    private final UserService userService;
    private final BankAccountService bankAccountService;
    private final BiometricPaymentService paymentService;
    private final PaymentProcessor paymentProcessor;

    public Main() {
        this.scanner = new Scanner(System.in);
        this.userService = new UserService();
        this.bankAccountService = new BankAccountService();
        this.paymentService = new BiometricPaymentService();
        this.paymentProcessor = this.paymentService;
    }

    public static void main(String[] args) {
        new Main().run();
    }

    private void run() {
        System.out.println("========================================");
        System.out.println("  NOTE: Educational Simulation Only");
        System.out.println("  Simulated biometrics & bank accounts");
        System.out.println("========================================");

        boolean running = true;
        while (running) {
            printMenu();
            Integer choice = readMenuChoice();
            if (choice == null) {
                System.out.println("\nInput stream closed. Exiting application.");
                break;
            }

            try {
                switch (choice) {
                    case 1 -> handleRegisterUser();
                    case 2 -> handleLinkBankAccount();
                    case 3 -> handleViewLinkedAccounts();
                    case 4 -> handleProcessPayment();
                    case 5 -> handleCheckBalance();
                    case 6 -> handleViewTransactionHistory();
                    case 7 -> {
                        System.out.println("\nThank you for using the Biometric Payment System. Goodbye!");
                        running = false;
                    }
                    default -> System.out.println("Invalid selection. Please choose an option between 1 and 7.");
                }
            } catch (EndOfInputException ex) {
                System.out.println("\nInput stream closed. Exiting application.");
                break;
            } catch (PaymentException ex) {
                System.out.println("\n[ERROR] " + ex.getMessage());
            } catch (RuntimeException ex) {
                System.out.println("\n[ERROR] An unexpected error occurred. Please check your input and try again.");
            }
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println("========================================");
        System.out.println("    BIOMETRIC PAYMENT SYSTEM");
        System.out.println("========================================");
        System.out.println();
        System.out.println("1. Register New User");
        System.out.println("2. Link Bank Account");
        System.out.println("3. View Linked Bank Accounts");
        System.out.println("4. Process Biometric Payment");
        System.out.println("5. Check Bank Account Balance");
        System.out.println("6. View Transaction History");
        System.out.println("7. Exit");
        System.out.println();
        System.out.println("========================================");
        System.out.print("Enter your choice (1-7): ");
    }

    private void handleRegisterUser() {
        System.out.println("\n--- Register New User ---");
        String name = readNonEmptyLine("Enter full name: ", "Name");
        String email = readNonEmptyLine("Enter email address: ", "Email");
        String biometricTemplate = readSensitiveLine("Enter simulated biometric template ID: ", "Biometric template");

        int userId = userService.registerUser(name, email, biometricTemplate);
        System.out.println("\nRegistration successful!");
        System.out.println("Your User ID: " + userId);
        System.out.println("Please remember your User ID and simulated biometric template for future payments.");
    }

    private void handleLinkBankAccount() {
        System.out.println("\n--- Link Bank Account ---");
        int userId = readPositiveInt("Enter User ID: ", "User ID");
        String bankName = readNonEmptyLine("Enter bank name (e.g., SBI, HDFC Bank, ICICI Bank): ", "Bank name");
        String accountHolder = readNonEmptyLine("Enter account holder name: ", "Account holder name");
        String last4 = readNonEmptyLine("Enter last 4 digits of simulated account number: ", "Last 4 digits");
        BigDecimal initialBalance = readNonNegativeAmount("Enter initial balance (Rs.): ");
        String upiPin = readSensitiveLine("Set simulated UPI PIN (4-6 digits): ", "UPI PIN");

        int accountId = bankAccountService.linkBankAccount(
                userId, bankName, accountHolder, last4, initialBalance, upiPin
        );

        System.out.println("\nBank account linked successfully!");
        System.out.println("Account ID   : " + accountId);
        System.out.println("Bank Name    : " + bankName.trim());
        System.out.println("Account Mask : XXXX-" + last4.trim());
    }

    private void handleViewLinkedAccounts() {
        System.out.println("\n--- View Linked Bank Accounts ---");
        int userId = readPositiveInt("Enter User ID: ", "User ID");
        User user = userService.getUserById(userId);
        if (user == null) {
            System.out.println("User ID " + userId + " was not found.");
            return;
        }

        List<BankAccount> accounts = bankAccountService.getAccountsByUserId(userId);
        System.out.println("\nLinked bank accounts for " + user.getName() + " (User ID: " + userId + "):");
        System.out.print(bankAccountService.formatAccountsTable(accounts));
    }

    private void handleProcessPayment() {
        System.out.println("\n--- Process Biometric Payment (Phone-Free & Card-Free) ---");
        int userId = readPositiveInt("Enter User ID: ", "User ID");
        String biometricInput = readSensitiveLine("Provide simulated biometric scan: ", "Biometric scan");

        // Step 1: Authenticate biometric identity before displaying linked bank accounts
        boolean authenticated = paymentService.authenticateBiometric(userId, biometricInput);
        if (!authenticated) {
            System.out.println("\nBiometric authentication failed. No bank accounts were accessed.");
            // Record the failed attempt using a nominal Rs. 0.01 audit amount because the schema
            // enforces CHECK (amount > 0.00) and the user has not yet entered a payment amount.
            BigDecimal auditNominalAmount = new BigDecimal("0.01");
            try {
                String failureResult = paymentProcessor.processPayment(
                        userId, 1, biometricInput, "0000", auditNominalAmount
                );
                System.out.println(failureResult);
                System.out.println("(Audit record logged with nominal amount Rs. 0.01 prior to checkout amount entry.)");
            } catch (PaymentException ex) {
                System.out.println("Result: FAILED [INVALID_BIOMETRIC] | " + ex.getMessage());
            }
            return;
        }

        System.out.println("\nBiometric authentication successful!");

        // Step 2: Retrieve and display linked bank accounts
        List<BankAccount> accounts = bankAccountService.getAccountsByUserId(userId);
        if (accounts.isEmpty()) {
            System.out.println("No bank accounts are linked to your profile. Please link an account first.");
            return;
        }

        System.out.println("\nSelect a linked bank account:");
        System.out.print(bankAccountService.formatAccountsTable(accounts));

        int accountId = readPositiveInt("Enter Account ID to pay from: ", "Account ID");
        BigDecimal amount = readPositiveAmount("Enter payment amount (Rs.): ");
        String upiPin = readSensitiveLine("Enter simulated UPI PIN (4-6 digits): ", "UPI PIN");

        // Steps 3-5: Re-verify biometric, check ownership, verify PIN, check balance, commit atomically
        String result = paymentProcessor.processPayment(userId, accountId, biometricInput, upiPin, amount);
        System.out.println("\n" + result);
    }

    private void handleCheckBalance() {
        System.out.println("\n--- Check Bank Account Balance ---");
        int userId = readPositiveInt("Enter User ID: ", "User ID");
        int accountId = readPositiveInt("Enter Account ID: ", "Account ID");

        BankAccount account = bankAccountService.getAccountByIdAndUser(userId, accountId);
        if (account == null) {
            System.out.println("Account ID " + accountId + " was not found for User ID " + userId + ".");
            return;
        }

        System.out.println("\nBank Name          : " + account.getBankName());
        System.out.println("Masked Account No. : " + account.getMaskedAccountNumber());
        System.out.println("Available Balance  : Rs. " + account.getAccountBalance().toPlainString());
    }

    private void handleViewTransactionHistory() {
        System.out.println("\n--- View Transaction History ---");
        int userId = readPositiveInt("Enter User ID: ", "User ID");
        User user = userService.getUserById(userId);
        if (user == null) {
            System.out.println("User ID " + userId + " was not found.");
            return;
        }

        List<Transaction> history = paymentService.getTransactionHistory(userId);
        if (history.isEmpty()) {
            System.out.println("No transactions found for " + user.getName() + ".");
            return;
        }

        System.out.println("\nTransaction history for " + user.getName() + " (User ID: " + userId + "):");
        String divider = "+----------------+--------------------------+--------------+---------+----------------------+---------------------+\n";
        System.out.print(divider);
        System.out.printf("| %-14s | %-24s | %12s | %-7s | %-20s | %-19s |%n",
                "Transaction ID", "Bank Account", "Amount", "Status", "Failure Reason", "Date");
        System.out.print(divider);

        for (Transaction txn : history) {
            String reason = txn.getFailureReason() != null ? txn.getFailureReason() : "-";
            String date = txn.getTxnTime() != null ? txn.getTxnTime().format(DATE_FORMATTER) : "-";
            System.out.printf("| %-14d | %-24s | %12s | %-7s | %-20s | %-19s |%n",
                    txn.getTxnId(),
                    truncate(txn.getAccountDisplayLabel(), 24),
                    "Rs. " + txn.getAmount().toPlainString(),
                    txn.getStatus(),
                    truncate(reason, 20),
                    date);
        }
        System.out.print(divider);
    }

    private Integer readMenuChoice() {
        try {
            if (!scanner.hasNextLine()) {
                return null;
            }
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) {
                return -1;
            }
            return Integer.parseInt(input);
        } catch (NumberFormatException ex) {
            return -1;
        } catch (NoSuchElementException ex) {
            return null;
        }
    }

    private String readLine(String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {
            throw new EndOfInputException();
        }
        return scanner.nextLine();
    }

    private String readNonEmptyLine(String prompt, String fieldName) {
        while (true) {
            String value = readLine(prompt);
            if (!value.isBlank()) {
                return value.trim();
            }
            System.out.println(fieldName + " cannot be empty. Please try again.");
        }
    }

    private String readSensitiveLine(String prompt, String fieldName) {
        Console console = System.console();
        while (true) {
            String value;
            if (console != null) {
                char[] chars = console.readPassword(prompt);
                if (chars == null) {
                    throw new EndOfInputException();
                }
                value = new String(chars);
                java.util.Arrays.fill(chars, '\0');
            } else {
                value = readLine(prompt);
            }

            if (!value.isBlank()) {
                return value;
            }
            System.out.println(fieldName + " cannot be empty. Please try again.");
        }
    }

    private int readPositiveInt(String prompt, String fieldName) {
        while (true) {
            String raw = readLine(prompt).trim();
            try {
                int value = Integer.parseInt(raw);
                InputValidator.validatePositiveId(value, fieldName);
                return value;
            } catch (NumberFormatException ex) {
                System.out.println("Please enter a valid positive whole number for " + fieldName + ".");
            } catch (PaymentException ex) {
                System.out.println(ex.getMessage());
            }
        }
    }

    private BigDecimal readNonNegativeAmount(String prompt) {
        while (true) {
            String raw = readLine(prompt).trim();
            try {
                BigDecimal amount = new BigDecimal(raw);
                return InputValidator.validateNonNegativeBalance(amount);
            } catch (NumberFormatException ex) {
                System.out.println("Please enter a valid numeric monetary value (e.g., 5000.00).");
            } catch (PaymentException ex) {
                System.out.println(ex.getMessage());
            }
        }
    }

    private BigDecimal readPositiveAmount(String prompt) {
        while (true) {
            String raw = readLine(prompt).trim();
            try {
                BigDecimal amount = new BigDecimal(raw);
                return InputValidator.validatePaymentAmount(amount);
            } catch (NumberFormatException ex) {
                System.out.println("Please enter a valid positive payment amount (e.g., 250.50).");
            } catch (PaymentException ex) {
                System.out.println(ex.getMessage());
            }
        }
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen - 3) + "...";
    }

    private static final class EndOfInputException extends RuntimeException {
    }
}
