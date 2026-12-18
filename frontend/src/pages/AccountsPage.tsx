import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AnimatePresence, motion } from 'framer-motion';
import { Eye, Fingerprint, Landmark, PlusCircle, RefreshCw, X } from 'lucide-react';
import { accountService } from '../services/accountService';
import { toApiError } from '../services/apiClient';
import type { AccountDto } from '../types/api';
import { formatCurrency, formatDateTime } from '../utils/formatters';
import { BankCard } from '../components/BankCard/BankCard';
import { SkeletonBox } from '../components/LoadingSkeleton/LoadingSkeleton';
import { useToast } from '../context/ToastContext';

export function AccountsPage() {
  const [accounts, setAccounts] = useState<AccountDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshingId, setRefreshingId] = useState<number | null>(null);
  const [selectedAccount, setSelectedAccount] = useState<AccountDto | null>(null);
  const [error, setError] = useState<string | null>(null);

  const { showToast } = useToast();
  const navigate = useNavigate();

  const loadAccounts = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await accountService.getAccounts();
      setAccounts(data);
    } catch (err) {
      setError(toApiError(err).message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadAccounts();
  }, []);

  const refreshSingle = async (accountId: number) => {
    setRefreshingId(accountId);
    try {
      const updated = await accountService.getAccount(accountId);
      setAccounts((prev) => prev.map((a) => (a.accountId === accountId ? updated : a)));
      if (selectedAccount?.accountId === accountId) {
        setSelectedAccount(updated);
      }
      showToast('success', 'Balance refreshed', `${updated.bankName}: ${formatCurrency(updated.balance)}`);
    } catch (err) {
      showToast('error', 'Refresh failed', toApiError(err).message);
    } finally {
      setRefreshingId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-xs font-bold uppercase tracking-widest text-brand-600">
            Multi-Bank Vault
          </p>
          <h1 className="mt-1 text-2xl font-extrabold tracking-tight text-navy-900">
            My Bank Accounts
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Only accounts owned by your authenticated session are returned from MySQL.
          </p>
        </div>
        <div className="flex gap-2.5">
          <button type="button" onClick={loadAccounts} className="btn-secondary">
            <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} />
            Refresh All
          </button>
          <Link to="/accounts/link" className="btn-primary">
            <PlusCircle className="h-4 w-4" />
            Link Account
          </Link>
        </div>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading && accounts.length === 0 ? (
        <div className="grid gap-5 md:grid-cols-2 xl:grid-cols-3">
          {[1, 2, 3].map((i) => (
            <SkeletonBox key={i} className="h-52 w-full rounded-2xl" />
          ))}
        </div>
      ) : accounts.length === 0 ? (
        <div className="card-surface flex flex-col items-center justify-center p-14 text-center">
          <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-brand-50 text-brand-600">
            <Landmark className="h-7 w-7" />
          </div>
          <h2 className="mt-4 text-lg font-bold text-navy-900">No linked bank accounts yet</h2>
          <p className="mt-1 max-w-sm text-sm text-slate-500">
            Link simulated accounts like SBI, HDFC Bank, ICICI Bank, or Axis Bank to start making
            biometric payments.
          </p>
          <Link to="/accounts/link" className="btn-primary mt-6">
            <PlusCircle className="h-4 w-4" />
            Link Your First Bank Account
          </Link>
        </div>
      ) : (
        <div className="grid gap-5 md:grid-cols-2 xl:grid-cols-3">
          {accounts.map((acc) => (
            <BankCard
              key={acc.accountId}
              account={acc}
              footer={
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => refreshSingle(acc.accountId)}
                      disabled={refreshingId === acc.accountId}
                      className="inline-flex items-center gap-1 rounded-lg bg-white/15 px-2.5 py-1.5 text-xs font-semibold text-white transition hover:bg-white/25"
                    >
                      <RefreshCw
                        className={`h-3.5 w-3.5 ${
                          refreshingId === acc.accountId ? 'animate-spin' : ''
                        }`}
                      />
                      Refresh
                    </button>
                    <button
                      type="button"
                      onClick={() => setSelectedAccount(acc)}
                      className="inline-flex items-center gap-1 rounded-lg bg-white/15 px-2.5 py-1.5 text-xs font-semibold text-white transition hover:bg-white/25"
                    >
                      <Eye className="h-3.5 w-3.5" />
                      Details
                    </button>
                  </div>
                  <button
                    type="button"
                    onClick={() => navigate(`/pay?accountId=${acc.accountId}`)}
                    className="inline-flex items-center gap-1 rounded-lg bg-white px-3 py-1.5 text-xs font-bold text-navy-900 transition hover:bg-blue-50"
                  >
                    <Fingerprint className="h-3.5 w-3.5 text-brand-600" />
                    Pay
                  </button>
                </div>
              }
            />
          ))}
        </div>
      )}

      {/* Account Details Modal */}
      <AnimatePresence>
        {selectedAccount && (
          <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              onClick={() => setSelectedAccount(null)}
              className="fixed inset-0 bg-navy-950/60 backdrop-blur-sm"
            />
            <motion.div
              initial={{ opacity: 0, scale: 0.95, y: 10 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.95, y: 10 }}
              className="relative z-10 w-full max-w-md rounded-2xl bg-white p-6 shadow-elevated"
            >
              <div className="flex items-center justify-between">
                <h3 className="text-lg font-bold text-navy-900">Account Details</h3>
                <button
                  type="button"
                  onClick={() => setSelectedAccount(null)}
                  className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
                >
                  <X className="h-5 w-5" />
                </button>
              </div>
              <dl className="mt-5 divide-y divide-slate-100 text-sm">
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Account ID</dt>
                  <dd className="font-mono font-semibold text-navy-900">
                    #{selectedAccount.accountId}
                  </dd>
                </div>
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Bank Name</dt>
                  <dd className="font-semibold text-navy-900">{selectedAccount.bankName}</dd>
                </div>
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Account Holder</dt>
                  <dd className="font-medium text-navy-900">{selectedAccount.accountHolder}</dd>
                </div>
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Masked Number</dt>
                  <dd className="font-mono font-medium text-navy-900">
                    {selectedAccount.maskedAccountNumber}
                  </dd>
                </div>
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Available Balance</dt>
                  <dd className="font-bold text-emerald-700 tabular-nums">
                    {formatCurrency(selectedAccount.balance)}
                  </dd>
                </div>
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Linked At</dt>
                  <dd className="font-medium text-navy-900">
                    {formatDateTime(selectedAccount.createdAt)}
                  </dd>
                </div>
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">UPI PIN Storage</dt>
                  <dd className="font-mono text-xs font-semibold text-emerald-700">
                    Salted PBKDF2 Hash
                  </dd>
                </div>
              </dl>
              <div className="mt-6 flex gap-3">
                <button
                  type="button"
                  onClick={() => {
                    const id = selectedAccount.accountId;
                    setSelectedAccount(null);
                    navigate(`/pay?accountId=${id}`);
                  }}
                  className="btn-primary flex-1"
                >
                  <Fingerprint className="h-4 w-4" />
                  Pay With This Account
                </button>
              </div>
            </motion.div>
          </div>
        )}
      </AnimatePresence>
    </div>
  );
}
