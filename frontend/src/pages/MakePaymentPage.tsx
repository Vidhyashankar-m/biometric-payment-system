import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import {
  ArrowLeft,
  ArrowRight,
  Check,
  CheckCircle2,
  Download,
  Eye,
  EyeOff,
  Fingerprint,
  Landmark,
  Lock,
  PlusCircle,
  Printer,
  RotateCcw,
  ShieldCheck,
  XCircle,
} from 'lucide-react';
import { accountService } from '../services/accountService';
import { paymentService } from '../services/paymentService';
import { toApiError } from '../services/apiClient';
import type { AccountDto, PaymentResultDto } from '../types/api';
import {
  formatCurrency,
  formatDateTime,
  generateIdempotencyKey,
  humanizeFailureReason,
} from '../utils/formatters';
import { validatePaymentAmountString } from '../utils/validators';
import { downloadReceiptTxt, type ReceiptData } from '../utils/receipt';
import {
  FingerprintScanner,
  type ScannerState,
} from '../components/FingerprintScanner/FingerprintScanner';
import { BankCard } from '../components/BankCard/BankCard';
import { useToast } from '../context/ToastContext';

type WizardStep = 1 | 2 | 3 | 4 | 5 | 6;

const STEP_LABELS = [
  { id: 1, title: 'Biometric Scan' },
  { id: 2, title: 'Select Bank' },
  { id: 3, title: 'Amount' },
  { id: 4, title: 'UPI PIN' },
  { id: 5, title: 'Processing' },
  { id: 6, title: 'Receipt' },
];

const PROCESSING_STAGES = [
  'Sending payment request to Java API',
  'Verifying biometric identity',
  'Checking selected account ownership',
  'Validating simulated UPI PIN',
  'Executing ACID balance update',
];

export function MakePaymentPage() {
  const [searchParams] = useSearchParams();
  const prefersReducedMotion = useReducedMotion();
  const { showToast } = useToast();

  const [step, setStep] = useState<WizardStep>(1);
  const [accounts, setAccounts] = useState<AccountDto[]>([]);
  const [accountsLoading, setAccountsLoading] = useState(true);
  const [accountsError, setAccountsError] = useState<string | null>(null);

  // Sensitive values kept strictly in transient React component memory only
  const [biometricTemplate, setBiometricTemplate] = useState('');
  const [showBio, setShowBio] = useState(false);
  const [scannerState, setScannerState] = useState<ScannerState>('idle');
  const [scanProgress, setScanProgress] = useState(0);

  const [selectedAccountId, setSelectedAccountId] = useState<number | null>(null);
  const [amountInput, setAmountInput] = useState('');
  const [noteInput, setNoteInput] = useState('');
  const [upiPin, setUpiPin] = useState('');
  const [showPin, setShowPin] = useState(false);

  const [validationError, setValidationError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [stageIndex, setStageIndex] = useState(0);
  const [paymentResult, setPaymentResult] = useState<PaymentResultDto | null>(null);
  const [networkError, setNetworkError] = useState<string | null>(null);
  const [wasReplay, setWasReplay] = useState(false);

  const selectedAccount = accounts.find((a) => a.accountId === selectedAccountId) ?? null;

  const loadAccounts = async () => {
    setAccountsLoading(true);
    setAccountsError(null);
    try {
      const data = await accountService.getAccounts();
      setAccounts(data);
      const presetId = Number(searchParams.get('accountId'));
      if (presetId && data.some((a) => a.accountId === presetId)) {
        setSelectedAccountId(presetId);
      } else if (data.length > 0 && selectedAccountId === null) {
        setSelectedAccountId(data[0].accountId);
      }
    } catch (err) {
      setAccountsError(toApiError(err).message);
    } finally {
      setAccountsLoading(false);
    }
  };

  useEffect(() => {
    void loadAccounts();
    // Ensure sensitive values are cleared if user leaves the page
    return () => {
      setBiometricTemplate('');
      setUpiPin('');
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleStartScan = () => {
    setValidationError(null);
    if (!biometricTemplate.trim()) {
      setValidationError('Enter your simulated fingerprint template before scanning.');
      return;
    }
    setScannerState('scanning');
    setScanProgress(20);
    const timer = window.setInterval(() => {
      setScanProgress((prev) => {
        if (prev >= 100) {
          window.clearInterval(timer);
          setScannerState('ready');
          return 100;
        }
        return prev + 25;
      });
    }, 180);
  };

  const handleProceedFromStep1 = () => {
    if (!biometricTemplate.trim()) {
      setValidationError('Simulated biometric input is required to continue.');
      return;
    }
    setValidationError(null);
    setStep(2);
  };

  const handleProceedFromStep2 = () => {
    if (!selectedAccountId) {
      setValidationError('Select one of your linked bank accounts.');
      return;
    }
    setValidationError(null);
    setStep(3);
  };

  const handleProceedFromStep3 = () => {
    const err = validatePaymentAmountString(amountInput);
    if (err) {
      setValidationError(err);
      return;
    }
    setValidationError(null);
    setStep(4);
  };

  const handleConfirmPayment = async () => {
    if (isSubmitting) return;
    setValidationError(null);

    if (!/^[0-9]{4,6}$/.test(upiPin)) {
      setValidationError('Enter a valid 4 to 6 digit simulated UPI PIN.');
      return;
    }
    if (!selectedAccountId) {
      setValidationError('No bank account selected.');
      return;
    }

    const numericAmount = Number(amountInput.trim());
    const idempotencyKey = generateIdempotencyKey();

    setIsSubmitting(true);
    setNetworkError(null);
    setPaymentResult(null);
    setWasReplay(false);
    setStageIndex(0);
    setStep(5);

    // Visual presentation stages while waiting on the authoritative backend response
    const stageTimer = window.setInterval(() => {
      setStageIndex((prev) => (prev < PROCESSING_STAGES.length - 1 ? prev + 1 : prev));
    }, 400);

    try {
      const [{ result, isReplay }] = await Promise.all([
        paymentService.processPayment(
          {
            accountId: selectedAccountId,
            amount: numericAmount,
            biometricTemplate,
            upiPin,
          },
          idempotencyKey
        ),
        new Promise((resolve) => window.setTimeout(resolve, 900)),
      ]);

      window.clearInterval(stageTimer);
      setStageIndex(PROCESSING_STAGES.length - 1);
      setPaymentResult(result);
      setWasReplay(isReplay);
      setStep(6);

      // Refresh accounts so displayed balances reflect MySQL truth immediately
      void loadAccounts();

      if (result.status === 'SUCCESS') {
        showToast(
          'success',
          'Payment successful',
          `${formatCurrency(result.amount)} debited from ${result.bankName ?? 'selected account'}.`
        );
      } else {
        showToast(
          'error',
          'Payment declined',
          humanizeFailureReason(result.failureReason)
        );
      }
    } catch (err) {
      window.clearInterval(stageTimer);
      const apiErr = toApiError(err);
      setNetworkError(apiErr.message);
      setStep(6);
      showToast('error', 'Payment request failed', apiErr.message);
    } finally {
      // Immediately purge sensitive credentials from React memory
      setBiometricTemplate('');
      setUpiPin('');
      setScannerState('idle');
      setScanProgress(0);
      setIsSubmitting(false);
    }
  };

  const handleReset = () => {
    setBiometricTemplate('');
    setUpiPin('');
    setAmountInput('');
    setNoteInput('');
    setScannerState('idle');
    setScanProgress(0);
    setValidationError(null);
    setPaymentResult(null);
    setNetworkError(null);
    setWasReplay(false);
    setStep(1);
    void loadAccounts();
  };

  const receiptPayload: ReceiptData | null = paymentResult
    ? {
        txnId: paymentResult.txnId,
        status: paymentResult.status,
        bankName: paymentResult.bankName ?? selectedAccount?.bankName ?? null,
        maskedAccountNumber:
          paymentResult.maskedAccountNumber ?? selectedAccount?.maskedAccountNumber ?? null,
        amount: paymentResult.amount,
        remainingBalance: paymentResult.remainingBalance,
        failureReason: paymentResult.failureReason,
        txnTime: paymentResult.txnTime,
        note: noteInput,
        isAuditPlaceholder: paymentResult.isAuditPlaceholder,
      }
    : null;

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="no-print">
        <p className="text-xs font-bold uppercase tracking-widest text-brand-600">
          Flagship Checkout Flow
        </p>
        <h1 className="mt-1 text-2xl font-extrabold tracking-tight text-navy-900 sm:text-3xl">
          Phone-Free &amp; Card-Free Payment
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          Biometric input and UPI PIN stay only in temporary component memory and are verified
          authoritatively by Java + MySQL.
        </p>
      </div>

      {/* Stepper Indicator */}
      <div className="no-print card-surface px-4 py-4 sm:px-6">
        <div className="flex items-center justify-between gap-2 overflow-x-auto">
          {STEP_LABELS.map((item, idx) => {
            const done = step > item.id;
            const active = step === item.id;
            return (
              <div key={item.id} className="flex flex-1 items-center gap-2 min-w-fit">
                <div className="flex items-center gap-2">
                  <span
                    className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-xs font-bold transition-colors ${
                      done
                        ? 'bg-emerald-600 text-white'
                        : active
                        ? 'bg-brand-600 text-white ring-4 ring-brand-500/15'
                        : 'bg-slate-100 text-slate-400'
                    }`}
                  >
                    {done ? <Check className="h-3.5 w-3.5" strokeWidth={3} /> : item.id}
                  </span>
                  <span
                    className={`hidden text-xs font-semibold sm:inline ${
                      active ? 'text-navy-900' : done ? 'text-emerald-700' : 'text-slate-400'
                    }`}
                  >
                    {item.title}
                  </span>
                </div>
                {idx < STEP_LABELS.length - 1 && (
                  <div
                    className={`mx-1 h-0.5 flex-1 rounded-full ${
                      step > item.id ? 'bg-emerald-500' : 'bg-slate-200'
                    }`}
                  />
                )}
              </div>
            );
          })}
        </div>
      </div>

      {/* Wizard Card */}
      <div className="card-surface overflow-hidden p-6 sm:p-8">
        <AnimatePresence mode="wait">
          {/* STEP 1 — Biometric Authentication Input */}
          {step === 1 && (
            <motion.div
              key="step-1"
              initial={prefersReducedMotion ? false : { opacity: 0, x: 16 }}
              animate={{ opacity: 1, x: 0 }}
              exit={prefersReducedMotion ? undefined : { opacity: 0, x: -16 }}
              transition={{ duration: 0.22 }}
              className="mx-auto max-w-lg space-y-6 text-center"
            >
              <div>
                <h2 className="text-xl font-extrabold text-navy-900">
                  Authenticate to Make Payment
                </h2>
                <p className="mt-1.5 text-sm text-slate-500">
                  Provide your simulated fingerprint template. The Java backend will perform
                  authoritative verification when you confirm payment.
                </p>
              </div>

              <div className="rounded-2xl border border-slate-100 bg-slate-50/80 py-7 px-4">
                <FingerprintScanner
                  state={scannerState}
                  progress={scanProgress}
                  label={
                    scannerState === 'ready'
                      ? 'Simulated Scan Captured'
                      : scannerState === 'scanning'
                      ? 'Simulating Biometric Capture...'
                      : 'Touch Sensor Simulation'
                  }
                  sublabel={
                    scannerState === 'ready'
                      ? 'Held in component memory only. Verified on backend at confirmation.'
                      : 'UI preview only — backend decides authentication result.'
                  }
                  buttonLabel="Start Fingerprint Scan"
                  onScanClick={handleStartScan}
                />
              </div>

              <div className="text-left">
                <label
                  htmlFor="payBioInput"
                  className="mb-1.5 block text-sm font-semibold text-navy-900"
                >
                  Simulated Fingerprint Input
                </label>
                <div className="relative">
                  <input
                    id="payBioInput"
                    type={showBio ? 'text' : 'password'}
                    autoComplete="off"
                    value={biometricTemplate}
                    onChange={(e) => {
                      setBiometricTemplate(e.target.value);
                      if (scannerState === 'ready') setScannerState('idle');
                    }}
                    placeholder="Enter your registered biometric template ID"
                    className="input-field pr-11 font-mono"
                  />
                  <button
                    type="button"
                    onClick={() => setShowBio((p) => !p)}
                    className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                    aria-label="Toggle biometric visibility"
                  >
                    {showBio ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                </div>
              </div>

              {validationError && (
                <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm text-rose-700">
                  {validationError}
                </div>
              )}

              <button
                type="button"
                onClick={handleProceedFromStep1}
                className="btn-primary w-full py-3"
              >
                Continue to Bank Selection
                <ArrowRight className="h-4 w-4" />
              </button>
            </motion.div>
          )}

          {/* STEP 2 — Select Bank Account */}
          {step === 2 && (
            <motion.div
              key="step-2"
              initial={prefersReducedMotion ? false : { opacity: 0, x: 16 }}
              animate={{ opacity: 1, x: 0 }}
              exit={prefersReducedMotion ? undefined : { opacity: 0, x: -16 }}
              transition={{ duration: 0.22 }}
              className="space-y-6"
            >
              <div>
                <h2 className="text-xl font-extrabold text-navy-900">Select Bank Account</h2>
                <p className="mt-1 text-sm text-slate-500">
                  Choose which linked MySQL bank account to debit for this payment.
                </p>
              </div>

              {accountsError && (
                <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                  {accountsError}
                </div>
              )}

              {accountsLoading ? (
                <div className="grid gap-4 sm:grid-cols-2">
                  {[1, 2].map((i) => (
                    <div key={i} className="h-44 animate-pulse rounded-2xl bg-slate-200/70" />
                  ))}
                </div>
              ) : accounts.length === 0 ? (
                <div className="flex flex-col items-center rounded-2xl border border-dashed border-slate-300 bg-slate-50 p-10 text-center">
                  <Landmark className="h-9 w-9 text-slate-400" />
                  <p className="mt-3 text-base font-bold text-navy-900">No linked bank accounts</p>
                  <p className="mt-1 text-sm text-slate-500">
                    Link at least one bank account before initiating a payment.
                  </p>
                  <Link to="/accounts/link" className="btn-primary mt-5">
                    <PlusCircle className="h-4 w-4" />
                    Link Bank Account
                  </Link>
                </div>
              ) : (
                <div className="grid gap-4 sm:grid-cols-2">
                  {accounts.map((acc) => (
                    <BankCard
                      key={acc.accountId}
                      account={acc}
                      selected={selectedAccountId === acc.accountId}
                      onSelect={() => setSelectedAccountId(acc.accountId)}
                    />
                  ))}
                </div>
              )}

              {validationError && (
                <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm text-rose-700">
                  {validationError}
                </div>
              )}

              <div className="flex items-center justify-between gap-3 pt-2">
                <button type="button" onClick={() => setStep(1)} className="btn-secondary">
                  <ArrowLeft className="h-4 w-4" />
                  Back
                </button>
                <button
                  type="button"
                  onClick={handleProceedFromStep2}
                  disabled={accounts.length === 0}
                  className="btn-primary px-6"
                >
                  Enter Amount
                  <ArrowRight className="h-4 w-4" />
                </button>
              </div>
            </motion.div>
          )}

          {/* STEP 3 — Enter Payment Details */}
          {step === 3 && (
            <motion.div
              key="step-3"
              initial={prefersReducedMotion ? false : { opacity: 0, x: 16 }}
              animate={{ opacity: 1, x: 0 }}
              exit={prefersReducedMotion ? undefined : { opacity: 0, x: -16 }}
              transition={{ duration: 0.22 }}
              className="mx-auto max-w-lg space-y-6"
            >
              <div>
                <h2 className="text-xl font-extrabold text-navy-900">Enter Payment Details</h2>
                <p className="mt-1 text-sm text-slate-500">
                  Paying from{' '}
                  <span className="font-semibold text-navy-900">
                    {selectedAccount?.bankName} ({selectedAccount?.maskedAccountNumber})
                  </span>{' '}
                  — Available:{' '}
                  <span className="font-semibold text-emerald-700 tabular-nums">
                    {formatCurrency(selectedAccount?.balance)}
                  </span>
                </p>
              </div>

              <div>
                <label
                  htmlFor="payAmount"
                  className="mb-1.5 block text-sm font-semibold text-navy-900"
                >
                  Payment Amount (₹)
                </label>
                <div className="relative">
                  <span className="absolute left-4 top-1/2 -translate-y-1/2 text-lg font-bold text-slate-400">
                    ₹
                  </span>
                  <input
                    id="payAmount"
                    type="text"
                    inputMode="decimal"
                    value={amountInput}
                    onChange={(e) => setAmountInput(e.target.value)}
                    placeholder="0.00"
                    className="input-field py-3.5 pl-9 font-mono text-xl font-bold tabular-nums"
                  />
                </div>
                <p className="mt-1.5 text-xs text-slate-500">
                  Must be greater than ₹0.00 with at most 2 decimal places (DECIMAL(10,2)).
                </p>
              </div>

              <div>
                <label
                  htmlFor="payNote"
                  className="mb-1.5 block text-sm font-semibold text-navy-900"
                >
                  Recipient / Merchant Note <span className="font-normal text-slate-400">(optional)</span>
                </label>
                <input
                  id="payNote"
                  type="text"
                  maxLength={80}
                  value={noteInput}
                  onChange={(e) => setNoteInput(e.target.value)}
                  placeholder="e.g., Campus Cafeteria"
                  className="input-field"
                />
                <p className="mt-1.5 text-xs font-medium text-amber-700">
                  Receipt display only — not persisted in the current database schema.
                </p>
              </div>

              {validationError && (
                <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm text-rose-700">
                  {validationError}
                </div>
              )}

              <div className="flex items-center justify-between gap-3 pt-2">
                <button type="button" onClick={() => setStep(2)} className="btn-secondary">
                  <ArrowLeft className="h-4 w-4" />
                  Back
                </button>
                <button type="button" onClick={handleProceedFromStep3} className="btn-primary px-6">
                  Continue to UPI PIN
                  <ArrowRight className="h-4 w-4" />
                </button>
              </div>
            </motion.div>
          )}

          {/* STEP 4 — UPI PIN */}
          {step === 4 && (
            <motion.div
              key="step-4"
              initial={prefersReducedMotion ? false : { opacity: 0, x: 16 }}
              animate={{ opacity: 1, x: 0 }}
              exit={prefersReducedMotion ? undefined : { opacity: 0, x: -16 }}
              transition={{ duration: 0.22 }}
              className="mx-auto max-w-md space-y-6 text-center"
            >
              <div>
                <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-brand-50 text-brand-600">
                  <Lock className="h-6 w-6" />
                </div>
                <h2 className="mt-3 text-xl font-extrabold text-navy-900">Enter Simulated UPI PIN</h2>
                <p className="mt-1 text-sm text-slate-500">
                  Confirming payment of{' '}
                  <span className="font-bold text-navy-900 tabular-nums">
                    {formatCurrency(Number(amountInput))}
                  </span>{' '}
                  from <span className="font-semibold text-navy-900">{selectedAccount?.bankName}</span>
                </p>
              </div>

              <div className="rounded-2xl border border-slate-100 bg-slate-50 p-4 text-left text-xs text-slate-600 space-y-1.5">
                <div className="flex justify-between">
                  <span>Account</span>
                  <span className="font-mono font-semibold text-navy-900">
                    {selectedAccount?.maskedAccountNumber}
                  </span>
                </div>
                <div className="flex justify-between">
                  <span>Amount</span>
                  <span className="font-bold text-navy-900 tabular-nums">
                    {formatCurrency(Number(amountInput))}
                  </span>
                </div>
                {noteInput.trim() && (
                  <div className="flex justify-between gap-4">
                    <span>Receipt Note</span>
                    <span className="truncate font-medium text-amber-700">{noteInput.trim()}</span>
                  </div>
                )}
              </div>

              <div className="text-left">
                <label
                  htmlFor="payPin"
                  className="mb-1.5 block text-sm font-semibold text-navy-900"
                >
                  UPI PIN (4–6 numeric digits)
                </label>
                <div className="relative">
                  <input
                    id="payPin"
                    type={showPin ? 'text' : 'password'}
                    inputMode="numeric"
                    maxLength={6}
                    autoComplete="off"
                    value={upiPin}
                    onChange={(e) => setUpiPin(e.target.value.replace(/[^0-9]/g, ''))}
                    placeholder="••••"
                    className="input-field py-3 pr-11 text-center font-mono text-2xl font-bold tracking-[0.5em]"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPin((p) => !p)}
                    className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                    aria-label={showPin ? 'Hide UPI PIN' : 'Show UPI PIN'}
                  >
                    {showPin ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                </div>
                <p className="mt-1.5 flex items-center gap-1.5 text-[11px] text-slate-500">
                  <ShieldCheck className="h-3.5 w-3.5 text-emerald-600" />
                  Cleared from browser memory immediately after submission.
                </p>
              </div>

              {validationError && (
                <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm text-rose-700">
                  {validationError}
                </div>
              )}

              <div className="flex items-center justify-between gap-3 pt-2">
                <button
                  type="button"
                  onClick={() => setStep(3)}
                  disabled={isSubmitting}
                  className="btn-secondary"
                >
                  <ArrowLeft className="h-4 w-4" />
                  Back
                </button>
                <button
                  type="button"
                  onClick={handleConfirmPayment}
                  disabled={isSubmitting}
                  className="btn-primary flex-1 py-3"
                >
                  <Fingerprint className="h-4 w-4" />
                  {isSubmitting ? 'Submitting...' : 'Confirm & Pay'}
                </button>
              </div>
            </motion.div>
          )}

          {/* STEP 5 — Processing Animation */}
          {step === 5 && (
            <motion.div
              key="step-5"
              initial={prefersReducedMotion ? false : { opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={prefersReducedMotion ? undefined : { opacity: 0 }}
              className="mx-auto max-w-md space-y-6 py-6 text-center"
            >
              <div className="relative mx-auto flex h-24 w-24 items-center justify-center">
                <span className="absolute inset-0 animate-ping rounded-full bg-brand-500/20" />
                <div className="relative flex h-20 w-20 items-center justify-center rounded-full bg-brand-600 text-white shadow-lg">
                  <Fingerprint className="h-10 w-10" />
                </div>
              </div>
              <div>
                <h2 className="text-xl font-extrabold text-navy-900">Processing Payment...</h2>
                <p className="mt-1 text-xs text-slate-500">
                  Awaiting authoritative result from Java JDBC &amp; MySQL. Do not close this tab.
                </p>
              </div>
              <ul className="space-y-2.5 rounded-2xl border border-slate-100 bg-slate-50 p-5 text-left text-sm">
                {PROCESSING_STAGES.map((label, idx) => (
                  <li key={label} className="flex items-center gap-3">
                    <span
                      className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-full text-[11px] font-bold ${
                        idx < stageIndex
                          ? 'bg-emerald-600 text-white'
                          : idx === stageIndex
                          ? 'bg-brand-600 text-white animate-pulse'
                          : 'bg-slate-200 text-slate-400'
                      }`}
                    >
                      {idx < stageIndex ? '✓' : idx + 1}
                    </span>
                    <span
                      className={
                        idx <= stageIndex ? 'font-medium text-navy-900' : 'text-slate-400'
                      }
                    >
                      {label}
                    </span>
                  </li>
                ))}
              </ul>
            </motion.div>
          )}

          {/* STEP 6 — Result & Receipt */}
          {step === 6 && (
            <motion.div
              key="step-6"
              initial={prefersReducedMotion ? false : { opacity: 0, scale: 0.96 }}
              animate={{ opacity: 1, scale: 1 }}
              transition={{ duration: 0.25 }}
              className="mx-auto max-w-lg space-y-6"
            >
              {networkError || !paymentResult ? (
                <div className="space-y-4 text-center">
                  <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-rose-100 text-rose-600">
                    <XCircle className="h-9 w-9" />
                  </div>
                  <h2 className="text-2xl font-extrabold text-navy-900">Payment Failed</h2>
                  <p className="text-sm text-rose-700">
                    {networkError ?? 'Unable to verify payment response from the backend.'}
                  </p>
                  <div className="flex flex-wrap justify-center gap-3 pt-2">
                    <button type="button" onClick={handleReset} className="btn-primary">
                      <RotateCcw className="h-4 w-4" />
                      Try Again
                    </button>
                    <Link to="/dashboard" className="btn-secondary">
                      Return to Dashboard
                    </Link>
                  </div>
                </div>
              ) : paymentResult.status === 'SUCCESS' ? (
                <div className="space-y-6">
                  <div className="text-center">
                    <motion.div
                      initial={prefersReducedMotion ? false : { scale: 0.5, opacity: 0 }}
                      animate={{ scale: 1, opacity: 1 }}
                      transition={{ type: 'spring', stiffness: 300, damping: 18 }}
                      className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-emerald-100 text-emerald-600"
                    >
                      <CheckCircle2 className="h-10 w-10" />
                    </motion.div>
                    <h2 className="mt-4 text-2xl font-extrabold text-navy-900">
                      Payment Successful!
                    </h2>
                    <p className="mt-1 text-3xl font-extrabold text-emerald-700 tabular-nums">
                      {formatCurrency(paymentResult.amount)}
                    </p>
                    {wasReplay && (
                      <p className="mt-1 text-xs font-semibold text-brand-600">
                        Duplicate request detected — returned original committed receipt.
                      </p>
                    )}
                  </div>

                  <dl className="divide-y divide-slate-100 rounded-2xl border border-slate-200/80 bg-slate-50/70 px-5 text-sm">
                    <div className="flex justify-between py-3">
                      <dt className="text-slate-500">Transaction ID</dt>
                      <dd className="font-mono font-bold text-navy-900">
                        #{paymentResult.txnId ?? 'N/A'}
                      </dd>
                    </div>
                    <div className="flex justify-between py-3">
                      <dt className="text-slate-500">Selected Bank</dt>
                      <dd className="font-semibold text-navy-900">
                        {paymentResult.bankName ?? 'N/A'}
                      </dd>
                    </div>
                    <div className="flex justify-between py-3">
                      <dt className="text-slate-500">Masked Account</dt>
                      <dd className="font-mono font-medium text-navy-900">
                        {paymentResult.maskedAccountNumber ?? 'N/A'}
                      </dd>
                    </div>
                    <div className="flex justify-between py-3">
                      <dt className="text-slate-500">Remaining Balance</dt>
                      <dd className="font-bold text-emerald-700 tabular-nums">
                        {paymentResult.remainingBalance != null
                          ? formatCurrency(paymentResult.remainingBalance)
                          : '—'}
                      </dd>
                    </div>
                    <div className="flex justify-between py-3">
                      <dt className="text-slate-500">Date &amp; Time</dt>
                      <dd className="font-medium text-navy-900">
                        {formatDateTime(paymentResult.txnTime)}
                      </dd>
                    </div>
                    {noteInput.trim() && (
                      <div className="py-3">
                        <dt className="text-slate-500">Recipient / Note</dt>
                        <dd className="mt-0.5 font-medium text-navy-900">{noteInput.trim()}</dd>
                        <p className="mt-0.5 text-[11px] text-amber-700">
                          Receipt only — not stored in the database schema
                        </p>
                      </div>
                    )}
                  </dl>

                  <div className="no-print grid gap-2.5 sm:grid-cols-2">
                    <button
                      type="button"
                      onClick={() => receiptPayload && downloadReceiptTxt(receiptPayload)}
                      className="btn-primary"
                    >
                      <Download className="h-4 w-4" />
                      Download Receipt
                    </button>
                    <button type="button" onClick={() => window.print()} className="btn-secondary">
                      <Printer className="h-4 w-4" />
                      Print Receipt
                    </button>
                    <button type="button" onClick={handleReset} className="btn-secondary">
                      <RotateCcw className="h-4 w-4" />
                      Make Another Payment
                    </button>
                    <Link to="/dashboard" className="btn-secondary">
                      Return to Dashboard
                    </Link>
                  </div>
                </div>
              ) : (
                <div className="space-y-6">
                  <div className="text-center">
                    <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-rose-100 text-rose-600">
                      <XCircle className="h-10 w-10" />
                    </div>
                    <h2 className="mt-4 text-2xl font-extrabold text-navy-900">
                      Payment Declined
                    </h2>
                    <p className="mt-1 inline-block rounded-full border border-rose-200 bg-rose-50 px-3 py-1 font-mono text-xs font-bold text-rose-700">
                      {paymentResult.failureReason ?? 'DECLINED'}
                    </p>
                    <p className="mt-2 text-sm text-slate-600">
                      {humanizeFailureReason(paymentResult.failureReason)}. No amount was deducted
                      from your account.
                    </p>
                  </div>

                  <dl className="divide-y divide-slate-100 rounded-2xl border border-slate-200/80 bg-slate-50/70 px-5 text-sm">
                    <div className="flex justify-between py-3">
                      <dt className="text-slate-500">Audit Transaction ID</dt>
                      <dd className="font-mono font-bold text-navy-900">
                        {paymentResult.txnId ? `#${paymentResult.txnId}` : 'N/A'}
                      </dd>
                    </div>
                    <div className="flex justify-between py-3">
                      <dt className="text-slate-500">Attempted Amount</dt>
                      <dd className="font-semibold text-navy-900 tabular-nums">
                        {formatCurrency(paymentResult.amount)}
                      </dd>
                    </div>
                    <div className="flex justify-between py-3">
                      <dt className="text-slate-500">Date &amp; Time</dt>
                      <dd className="font-medium text-navy-900">
                        {formatDateTime(paymentResult.txnTime)}
                      </dd>
                    </div>
                  </dl>

                  <div className="no-print flex flex-wrap justify-center gap-3">
                    <button type="button" onClick={handleReset} className="btn-primary px-6">
                      <RotateCcw className="h-4 w-4" />
                      Try Another Payment
                    </button>
                    <Link to="/transactions" className="btn-secondary">
                      View Audit History
                    </Link>
                  </div>
                </div>
              )}
            </motion.div>
          )}
        </AnimatePresence>
      </div>
    </div>
  );
}
