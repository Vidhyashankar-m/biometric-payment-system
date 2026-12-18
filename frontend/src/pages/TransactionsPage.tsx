import { useEffect, useMemo, useState } from 'react';
import { ChevronLeft, ChevronRight, Download, RefreshCw, Search } from 'lucide-react';
import { transactionService } from '../services/transactionService';
import { toApiError } from '../services/apiClient';
import type { TransactionDto } from '../types/api';
import { formatCurrency, formatDateTime, humanizeFailureReason } from '../utils/formatters';
import { downloadReceiptTxt, type ReceiptData } from '../utils/receipt';
import { StatusBadge } from '../components/StatusBadge/StatusBadge';
import { ReceiptModal } from '../components/ReceiptModal/ReceiptModal';
import { SkeletonBox } from '../components/LoadingSkeleton/LoadingSkeleton';

const PAGE_SIZE = 10;

export function TransactionsPage() {
  const [transactions, setTransactions] = useState<TransactionDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'SUCCESS' | 'FAILED' | 'AUDIT'>('ALL');
  const [bankFilter, setBankFilter] = useState('ALL');
  const [sortOrder, setSortOrder] = useState<'NEWEST' | 'OLDEST'>('NEWEST');
  const [page, setPage] = useState(1);

  const [receipt, setReceipt] = useState<ReceiptData | null>(null);

  const loadTransactions = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await transactionService.getTransactions();
      setTransactions(data);
    } catch (err) {
      setError(toApiError(err).message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadTransactions();
  }, []);

  const banks = useMemo(() => {
    const unique = new Set<string>();
    transactions.forEach((t) => {
      if (t.bankName) unique.add(t.bankName);
    });
    return Array.from(unique).sort();
  }, [transactions]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    const list = transactions.filter((t) => {
      if (statusFilter === 'SUCCESS' && t.status !== 'SUCCESS') return false;
      if (statusFilter === 'FAILED' && (t.status !== 'FAILED' || t.isAuditPlaceholder)) return false;
      if (statusFilter === 'AUDIT' && !t.isAuditPlaceholder) return false;
      if (bankFilter !== 'ALL' && (t.bankName ?? '') !== bankFilter) return false;
      if (q) {
        const hay = [
          String(t.txnId),
          t.bankName ?? '',
          t.accountNumberLast4 ?? '',
          t.status,
          t.failureReason ?? '',
          t.isAuditPlaceholder ? 'auth audit attempt no charge' : '',
        ]
          .join(' ')
          .toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    return [...list].sort((a, b) =>
      sortOrder === 'NEWEST' ? b.txnId - a.txnId : a.txnId - b.txnId
    );
  }, [transactions, search, statusFilter, bankFilter, sortOrder]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const paginated = filtered.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE);

  const openReceipt = (txn: TransactionDto) => {
    setReceipt({
      txnId: txn.txnId,
      status: txn.status,
      bankName: txn.bankName,
      maskedAccountNumber: txn.maskedAccountNumber,
      amount: txn.amount,
      failureReason: txn.failureReason,
      txnTime: txn.txnTime,
      isAuditPlaceholder: txn.isAuditPlaceholder,
    });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-xs font-bold uppercase tracking-widest text-brand-600">
            Audit Ledger
          </p>
          <h1 className="mt-1 text-2xl font-extrabold tracking-tight text-navy-900">
            Transaction History
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Both successful and declined payment attempts are preserved permanently in MySQL.
          </p>
        </div>
        <button type="button" onClick={loadTransactions} className="btn-secondary">
          <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {/* Filters */}
      <div className="card-surface grid gap-3 p-4 md:grid-cols-12">
        <div className="relative md:col-span-5">
          <Search className="absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(1);
            }}
            placeholder="Search by ID, bank, last 4, or reason..."
            className="input-field pl-10"
          />
        </div>

        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value as 'ALL' | 'SUCCESS' | 'FAILED' | 'AUDIT');
            setPage(1);
          }}
          className="input-field md:col-span-2"
          aria-label="Filter by status"
        >
          <option value="ALL">All Statuses</option>
          <option value="SUCCESS">Successful</option>
          <option value="FAILED">Failed Payments</option>
          <option value="AUDIT">Auth Audit Events</option>
        </select>

        <select
          value={bankFilter}
          onChange={(e) => {
            setBankFilter(e.target.value);
            setPage(1);
          }}
          className="input-field md:col-span-3"
          aria-label="Filter by bank"
        >
          <option value="ALL">All Banks</option>
          {banks.map((b) => (
            <option key={b} value={b}>
              {b}
            </option>
          ))}
        </select>

        <select
          value={sortOrder}
          onChange={(e) => setSortOrder(e.target.value as 'NEWEST' | 'OLDEST')}
          className="input-field md:col-span-2"
          aria-label="Sort by date"
        >
          <option value="NEWEST">Newest First</option>
          <option value="OLDEST">Oldest First</option>
        </select>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {/* Table */}
      <div className="card-surface overflow-hidden">
        {loading && transactions.length === 0 ? (
          <div className="space-y-3 p-6">
            {[1, 2, 3, 4, 5].map((i) => (
              <SkeletonBox key={i} className="h-12 w-full" />
            ))}
          </div>
        ) : paginated.length === 0 ? (
          <div className="p-12 text-center">
            <p className="text-base font-bold text-navy-900">No matching transactions</p>
            <p className="mt-1 text-sm text-slate-500">
              Try adjusting your filters or initiate a payment from Make Payment.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[780px] text-left text-sm">
              <thead className="border-b border-slate-100 bg-slate-50/80 text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3.5">Txn ID</th>
                  <th className="px-5 py-3.5">Date &amp; Time</th>
                  <th className="px-5 py-3.5">Bank Account</th>
                  <th className="px-5 py-3.5 text-right">Amount</th>
                  <th className="px-5 py-3.5">Status</th>
                  <th className="px-5 py-3.5">Reason / Note</th>
                  <th className="px-5 py-3.5 text-right">Receipt</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {paginated.map((txn) => (
                  <tr
                    key={txn.txnId}
                    onClick={() => openReceipt(txn)}
                    className="cursor-pointer transition hover:bg-slate-50/90"
                  >
                    <td className="px-5 py-3.5 font-mono font-semibold text-navy-900">
                      #{txn.txnId}
                    </td>
                    <td className="px-5 py-3.5 text-slate-600">
                      {formatDateTime(txn.txnTime)}
                    </td>
                    <td className="px-5 py-3.5">
                      {txn.bankName ? (
                        <div>
                          <p className="font-semibold text-navy-900">{txn.bankName}</p>
                          <p className="font-mono text-xs text-slate-500">
                            {txn.maskedAccountNumber ?? '—'}
                          </p>
                        </div>
                      ) : (
                        <span className="text-slate-400">N/A</span>
                      )}
                    </td>
                    <td className="px-5 py-3.5 text-right font-bold tabular-nums">
                      {txn.isAuditPlaceholder ? (
                        <span className="text-xs font-semibold text-amber-700">No Charge</span>
                      ) : (
                        <span
                          className={
                            txn.status === 'SUCCESS' ? 'text-navy-900' : 'text-rose-600'
                          }
                        >
                          {formatCurrency(txn.amount)}
                        </span>
                      )}
                    </td>
                    <td className="px-5 py-3.5">
                      <StatusBadge
                        status={txn.status}
                        isAuditPlaceholder={txn.isAuditPlaceholder}
                      />
                    </td>
                    <td className="px-5 py-3.5 text-xs text-slate-600">
                      {txn.isAuditPlaceholder ? (
                        <span className="font-medium text-amber-700">
                          Auth Audit Attempt — No Charge
                        </span>
                      ) : txn.failureReason ? (
                        <span title={humanizeFailureReason(txn.failureReason)}>
                          <span className="font-mono font-semibold text-rose-700">
                            {txn.failureReason}
                          </span>
                        </span>
                      ) : (
                        <span className="text-emerald-700">Committed</span>
                      )}
                    </td>
                    <td className="px-5 py-3.5 text-right">
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          downloadReceiptTxt({
                            txnId: txn.txnId,
                            status: txn.status,
                            bankName: txn.bankName,
                            maskedAccountNumber: txn.maskedAccountNumber,
                            amount: txn.amount,
                            failureReason: txn.failureReason,
                            txnTime: txn.txnTime,
                            isAuditPlaceholder: txn.isAuditPlaceholder,
                          });
                        }}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-navy-900 transition hover:bg-white"
                      >
                        <Download className="h-3.5 w-3.5" />
                        .txt
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {/* Pagination */}
        {filtered.length > PAGE_SIZE && (
          <div className="flex items-center justify-between border-t border-slate-100 px-5 py-3 text-xs text-slate-600">
            <span>
              Showing {(safePage - 1) * PAGE_SIZE + 1}–
              {Math.min(safePage * PAGE_SIZE, filtered.length)} of {filtered.length} records
            </span>
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={safePage <= 1}
                onClick={() => setPage((p) => Math.max(1, p - 1))}
                className="btn-secondary px-2.5 py-1.5 text-xs"
              >
                <ChevronLeft className="h-3.5 w-3.5" />
                Prev
              </button>
              <span className="font-semibold text-navy-900">
                Page {safePage} / {totalPages}
              </span>
              <button
                type="button"
                disabled={safePage >= totalPages}
                onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                className="btn-secondary px-2.5 py-1.5 text-xs"
              >
                Next
                <ChevronRight className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        )}
      </div>

      <ReceiptModal receipt={receipt} onClose={() => setReceipt(null)} />
    </div>
  );
}
