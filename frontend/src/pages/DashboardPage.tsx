import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import {
  ArrowRight,
  CheckCircle2,
  CreditCard,
  Fingerprint,
  History,
  Landmark,
  PlusCircle,
  RefreshCw,
  Wallet,
  XCircle,
} from 'lucide-react';
import {
  Area,
  AreaChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { dashboardService } from '../services/dashboardService';
import { toApiError } from '../services/apiClient';
import type { DashboardSummaryDto } from '../types/api';
import {
  formatCurrency,
  formatDateTime,
  formatMonthLabel,
  humanizeFailureReason,
} from '../utils/formatters';
import { StatusBadge } from '../components/StatusBadge/StatusBadge';
import { DashboardSkeleton } from '../components/LoadingSkeleton/LoadingSkeleton';

export function DashboardPage() {
  const [summary, setSummary] = useState<DashboardSummaryDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadSummary = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await dashboardService.getSummary();
      setSummary(data);
    } catch (err) {
      setError(toApiError(err).message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadSummary();
  }, []);

  const chartData =
    summary?.monthlySpending.map((pt) => ({
      ...pt,
      label: formatMonthLabel(pt.month),
      amountNum: Number(pt.amount),
    })) ?? [];

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-xs font-bold uppercase tracking-widest text-brand-600">
            Overview
          </p>
          <h1 className="mt-1 text-2xl font-extrabold tracking-tight text-navy-900 sm:text-3xl">
            Welcome back{summary?.user.name ? `, ${summary.user.name}` : ''}
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Live balances and transactions fetched directly from MySQL via Java JDBC.
          </p>
        </div>
        <div className="flex flex-wrap gap-2.5">
          <button type="button" onClick={loadSummary} className="btn-secondary">
            <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
          <Link to="/pay" className="btn-primary">
            <Fingerprint className="h-4 w-4" />
            Make Payment
          </Link>
        </div>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading && !summary ? (
        <DashboardSkeleton />
      ) : summary ? (
        <motion.div
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          className="space-y-6"
        >
          {/* KPI Cards */}
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <div className="card-surface p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Total Balance
                </span>
                <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-50 text-brand-600">
                  <Wallet className="h-4.5 w-4.5" />
                </div>
              </div>
              <p className="mt-3 text-2xl font-extrabold tracking-tight text-navy-900 tabular-nums">
                {formatCurrency(summary.totalBalance)}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Across {summary.linkedAccountCount} linked{' '}
                {summary.linkedAccountCount === 1 ? 'account' : 'accounts'}
              </p>
            </div>

            <div className="card-surface p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Linked Banks
                </span>
                <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-violet-50 text-accent-600">
                  <Landmark className="h-4.5 w-4.5" />
                </div>
              </div>
              <p className="mt-3 text-2xl font-extrabold tracking-tight text-navy-900 tabular-nums">
                {summary.linkedAccountCount}
              </p>
              <p className="mt-1 text-xs text-slate-500">Total spending: {formatCurrency(summary.totalSpending)}</p>
            </div>

            <div className="card-surface p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Successful Payments
                </span>
                <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-50 text-emerald-600">
                  <CheckCircle2 className="h-4.5 w-4.5" />
                </div>
              </div>
              <p className="mt-3 text-2xl font-extrabold tracking-tight text-emerald-700 tabular-nums">
                {summary.successfulTransactionCount}
              </p>
              <p className="mt-1 text-xs text-slate-500">Atomically committed in MySQL</p>
            </div>

            <div className="card-surface p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Declined Payments
                </span>
                <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-rose-50 text-rose-600">
                  <XCircle className="h-4.5 w-4.5" />
                </div>
              </div>
              <p className="mt-3 text-2xl font-extrabold tracking-tight text-rose-700 tabular-nums">
                {summary.failedTransactionCount}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                {summary.auditAttemptCount > 0
                  ? `+ ${summary.auditAttemptCount} auth audit event${summary.auditAttemptCount > 1 ? 's' : ''} (no charge)`
                  : 'Zero balance deducted on decline'}
              </p>
            </div>
          </div>

          {/* Quick Actions */}
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Link
              to="/pay"
              className="card-surface flex items-center gap-3.5 p-4 transition hover:-translate-y-0.5 hover:border-brand-300"
            >
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-600 text-white">
                <Fingerprint className="h-5 w-5" />
              </div>
              <div>
                <p className="text-sm font-bold text-navy-900">Make Payment</p>
                <p className="text-xs text-slate-500">Biometric checkout wizard</p>
              </div>
            </Link>
            <Link
              to="/accounts/link"
              className="card-surface flex items-center gap-3.5 p-4 transition hover:-translate-y-0.5 hover:border-brand-300"
            >
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-navy-900 text-white">
                <PlusCircle className="h-5 w-5" />
              </div>
              <div>
                <p className="text-sm font-bold text-navy-900">Link Bank Account</p>
                <p className="text-xs text-slate-500">Add SBI, HDFC, ICICI, Axis</p>
              </div>
            </Link>
            <Link
              to="/accounts"
              className="card-surface flex items-center gap-3.5 p-4 transition hover:-translate-y-0.5 hover:border-brand-300"
            >
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-violet-100 text-accent-600">
                <CreditCard className="h-5 w-5" />
              </div>
              <div>
                <p className="text-sm font-bold text-navy-900">View Accounts</p>
                <p className="text-xs text-slate-500">Balances &amp; masked cards</p>
              </div>
            </Link>
            <Link
              to="/transactions"
              className="card-surface flex items-center gap-3.5 p-4 transition hover:-translate-y-0.5 hover:border-brand-300"
            >
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-emerald-100 text-emerald-700">
                <History className="h-5 w-5" />
              </div>
              <div>
                <p className="text-sm font-bold text-navy-900">Transaction History</p>
                <p className="text-xs text-slate-500">Audit log &amp; receipts</p>
              </div>
            </Link>
          </div>

          {/* Chart & Recent Transactions */}
          <div className="grid gap-6 lg:grid-cols-3">
            <div className="card-surface p-6 lg:col-span-2">
              <div className="flex items-center justify-between">
                <div>
                  <h2 className="text-base font-bold text-navy-900">Monthly Spending</h2>
                  <p className="text-xs text-slate-500">
                    Calculated from committed SUCCESS transactions only
                  </p>
                </div>
              </div>

              {chartData.length === 0 ? (
                <div className="mt-6 flex h-64 flex-col items-center justify-center rounded-xl border border-dashed border-slate-200 bg-slate-50/70 px-6 text-center">
                  <Landmark className="h-8 w-8 text-slate-400" />
                  <p className="mt-3 text-sm font-semibold text-navy-900">No spending data yet</p>
                  <p className="mt-1 max-w-xs text-xs text-slate-500">
                    Complete a successful biometric payment to populate this chart with live MySQL data.
                  </p>
                </div>
              ) : (
                <div className="mt-6 h-64 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={chartData} margin={{ top: 10, right: 12, left: 4, bottom: 0 }}>
                      <defs>
                        <linearGradient id="spendGradient" x1="0" y1="0" x2="0" y2="1">
                          <stop offset="5%" stopColor="#2E66F5" stopOpacity={0.28} />
                          <stop offset="95%" stopColor="#2E66F5" stopOpacity={0.02} />
                        </linearGradient>
                      </defs>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                      <XAxis dataKey="label" tick={{ fontSize: 12, fill: '#64748B' }} axisLine={false} tickLine={false} />
                      <YAxis
                        tick={{ fontSize: 12, fill: '#64748B' }}
                        axisLine={false}
                        tickLine={false}
                        tickFormatter={(v) => `₹${v}`}
                      />
                      <Tooltip
                        formatter={(value: number) => [formatCurrency(value), 'Spending']}
                        contentStyle={{
                          borderRadius: '12px',
                          border: '1px solid #E2E8F0',
                          boxShadow: '0 8px 24px -12px rgba(11,22,44,0.18)',
                        }}
                      />
                      <Area
                        type="monotone"
                        dataKey="amountNum"
                        stroke="#2E66F5"
                        strokeWidth={2.5}
                        fill="url(#spendGradient)"
                      />
                    </AreaChart>
                  </ResponsiveContainer>
                </div>
              )}
            </div>

            <div className="card-surface flex flex-col p-6">
              <div className="flex items-center justify-between">
                <h2 className="text-base font-bold text-navy-900">Recent Activity</h2>
                <Link
                  to="/transactions"
                  className="inline-flex items-center gap-1 text-xs font-semibold text-brand-600 hover:underline"
                >
                  View all
                  <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>

              {summary.recentTransactions.length === 0 ? (
                <div className="mt-6 flex flex-1 flex-col items-center justify-center rounded-xl border border-dashed border-slate-200 bg-slate-50/70 p-6 text-center">
                  <History className="h-7 w-7 text-slate-400" />
                  <p className="mt-2 text-sm font-semibold text-navy-900">No transactions yet</p>
                  <p className="mt-1 text-xs text-slate-500">
                    Link an account and run your first payment.
                  </p>
                </div>
              ) : (
                <ul className="mt-4 divide-y divide-slate-100">
                  {summary.recentTransactions.map((txn) => (
                    <li key={txn.txnId} className="flex items-start justify-between gap-3 py-3">
                      <div className="min-w-0">
                        <p className="truncate text-sm font-semibold text-navy-900">
                          {txn.isAuditPlaceholder
                            ? 'Auth Audit Attempt'
                            : txn.bankName
                            ? `${txn.bankName} ${txn.accountNumberLast4 ? `(••${txn.accountNumberLast4})` : ''}`
                            : `Transaction #${txn.txnId}`}
                        </p>
                        <p className="mt-0.5 text-[11px] text-slate-500">
                          {txn.isAuditPlaceholder
                            ? 'No Charge — ' + formatDateTime(txn.txnTime)
                            : txn.failureReason
                            ? humanizeFailureReason(txn.failureReason)
                            : formatDateTime(txn.txnTime)}
                        </p>
                      </div>
                      <div className="flex shrink-0 flex-col items-end gap-1">
                        <span
                          className={`text-sm font-bold tabular-nums ${
                            txn.isAuditPlaceholder
                              ? 'text-amber-700'
                              : txn.status === 'SUCCESS'
                              ? 'text-navy-900'
                              : 'text-rose-600'
                          }`}
                        >
                          {txn.isAuditPlaceholder ? 'No Charge' : formatCurrency(txn.amount)}
                        </span>
                        <StatusBadge
                          status={txn.status}
                          isAuditPlaceholder={txn.isAuditPlaceholder}
                        />
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </motion.div>
      ) : null}
    </div>
  );
}
