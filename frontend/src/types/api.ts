export interface UserDto {
  userId: number;
  name: string;
  email: string;
  createdAt: string | null;
}

export interface AuthResponse {
  token: string;
  expiresAt: string;
  user: UserDto;
}

export interface ProfileResponse {
  user: UserDto;
  linkedAccountCount: number;
  biometricEnrolled: boolean;
  simulationNotice: string;
}

export interface HealthResponse {
  status: 'UP' | 'DEGRADED';
  databaseConnected: boolean;
  service: string;
  simulationNotice: string;
}

export interface AccountDto {
  accountId: number;
  bankName: string;
  accountHolder: string;
  accountNumberLast4: string;
  maskedAccountNumber: string;
  balance: number;
  status: string;
  createdAt: string | null;
}

export interface TransactionDto {
  txnId: number;
  accountId: number | null;
  bankName: string | null;
  accountNumberLast4: string | null;
  maskedAccountNumber: string | null;
  amount: number;
  status: 'SUCCESS' | 'FAILED';
  failureReason: string | null;
  txnTime: string | null;
  isAuditPlaceholder: boolean;
}

export interface PaymentResultDto {
  status: 'SUCCESS' | 'FAILED';
  txnId: number | null;
  failureReason: string | null;
  message: string;
  accountId: number | null;
  bankName: string | null;
  maskedAccountNumber: string | null;
  amount: number;
  remainingBalance: number | null;
  txnTime: string;
  isAuditPlaceholder: boolean;
}

export interface MonthlySpendingPoint {
  month: string;
  amount: number;
  count: number;
}

export interface BankSpendingPoint {
  bankName: string;
  amount: number;
  count: number;
}

export interface DashboardSummaryDto {
  user: UserDto;
  linkedAccountCount: number;
  totalBalance: number;
  successfulTransactionCount: number;
  failedTransactionCount: number;
  auditAttemptCount: number;
  totalSpending: number;
  accounts: AccountDto[];
  recentTransactions: TransactionDto[];
  monthlySpending: MonthlySpendingPoint[];
  spendingByBank: BankSpendingPoint[];
}

export interface ApiError {
  message: string;
  code: string;
  status: number;
}
