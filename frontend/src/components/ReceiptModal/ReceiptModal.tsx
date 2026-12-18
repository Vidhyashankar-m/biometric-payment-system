import { AnimatePresence, motion } from 'framer-motion';
import { Download, Printer, X } from 'lucide-react';
import { formatCurrency, formatDateTime, humanizeFailureReason } from '../../utils/formatters';
import { downloadReceiptTxt, type ReceiptData } from '../../utils/receipt';
import { StatusBadge } from '../StatusBadge/StatusBadge';

interface ReceiptModalProps {
  receipt: ReceiptData | null;
  onClose: () => void;
}

export function ReceiptModal({ receipt, onClose }: ReceiptModalProps) {
  return (
    <AnimatePresence>
      {receipt && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            onClick={onClose}
            className="no-print fixed inset-0 bg-navy-950/60 backdrop-blur-sm"
          />
          <motion.div
            initial={{ opacity: 0, scale: 0.95, y: 12 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.95, y: 12 }}
            transition={{ duration: 0.2 }}
            role="dialog"
            aria-modal="true"
            aria-labelledby="receipt-modal-title"
            className="relative z-10 w-full max-w-md overflow-hidden rounded-2xl bg-white shadow-elevated"
          >
            <div className="flex items-center justify-between border-b border-slate-100 bg-navy-900 px-6 py-4 text-white">
              <div>
                <h3 id="receipt-modal-title" className="text-base font-bold">Transaction Receipt</h3>
                <p className="text-xs text-slate-300">Educational Simulation Record</p>
              </div>
              <button
                type="button"
                onClick={onClose}
                className="no-print rounded-lg p-1.5 text-slate-300 transition hover:bg-white/10 hover:text-white"
                aria-label="Close receipt modal"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="space-y-4 p-6">
              <div className="flex flex-col items-center rounded-xl bg-slate-50 px-4 py-5 text-center">
                <StatusBadge
                  status={receipt.status}
                  isAuditPlaceholder={receipt.isAuditPlaceholder}
                />
                <p className="mt-3 text-3xl font-extrabold tracking-tight text-navy-900 tabular-nums">
                  {receipt.isAuditPlaceholder ? 'No Charge' : formatCurrency(receipt.amount)}
                </p>
                {receipt.isAuditPlaceholder && (
                  <p className="mt-1 text-xs text-amber-700">
                    Auth Audit Attempt — No Charge (schema placeholder ₹0.01)
                  </p>
                )}
              </div>

              <dl className="divide-y divide-slate-100 text-sm">
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Transaction ID</dt>
                  <dd className="font-mono font-semibold text-navy-900">
                    {receipt.txnId ? `#${receipt.txnId}` : 'N/A'}
                  </dd>
                </div>
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Date &amp; Time</dt>
                  <dd className="font-medium text-navy-900">{formatDateTime(receipt.txnTime)}</dd>
                </div>
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Bank</dt>
                  <dd className="font-medium text-navy-900">{receipt.bankName ?? 'N/A'}</dd>
                </div>
                <div className="flex justify-between py-2.5">
                  <dt className="text-slate-500">Account Number</dt>
                  <dd className="font-mono font-medium text-navy-900">
                    {receipt.maskedAccountNumber ?? 'N/A'}
                  </dd>
                </div>
                {receipt.status === 'SUCCESS' && receipt.remainingBalance != null && (
                  <div className="flex justify-between py-2.5">
                    <dt className="text-slate-500">Remaining Balance</dt>
                    <dd className="font-semibold text-emerald-700 tabular-nums">
                      {formatCurrency(receipt.remainingBalance)}
                    </dd>
                  </div>
                )}
                {receipt.status === 'FAILED' && receipt.failureReason && (
                  <div className="flex justify-between gap-4 py-2.5">
                    <dt className="shrink-0 text-slate-500">Reason</dt>
                    <dd className="text-right font-medium text-rose-700">
                      <span className="font-mono text-xs">{receipt.failureReason}</span>
                      <br />
                      <span className="text-xs font-normal text-slate-600">
                        {humanizeFailureReason(receipt.failureReason)}
                      </span>
                    </dd>
                  </div>
                )}
                {receipt.note && receipt.note.trim() && (
                  <div className="py-2.5">
                    <dt className="text-slate-500">Recipient / Note</dt>
                    <dd className="mt-0.5 font-medium text-navy-900">{receipt.note.trim()}</dd>
                    <p className="mt-0.5 text-[11px] text-amber-700">
                      Receipt only — not stored in the database schema
                    </p>
                  </div>
                )}
              </dl>

              <div className="no-print flex gap-3 pt-2">
                <button
                  type="button"
                  onClick={() => downloadReceiptTxt(receipt)}
                  className="btn-primary flex-1"
                >
                  <Download className="h-4 w-4" />
                  Download .txt
                </button>
                <button
                  type="button"
                  onClick={() => window.print()}
                  className="btn-secondary flex-1"
                >
                  <Printer className="h-4 w-4" />
                  Print
                </button>
              </div>
            </div>
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );
}
