import { motion } from 'framer-motion';
import { Check, Landmark, ShieldCheck } from 'lucide-react';
import type { AccountDto } from '../../types/api';
import { formatCurrency, getBankAccent } from '../../utils/formatters';

interface BankCardProps {
  account: AccountDto;
  selected?: boolean;
  onSelect?: () => void;
  footer?: React.ReactNode;
}

export function BankCard({ account, selected = false, onSelect, footer }: BankCardProps) {
  const accent = getBankAccent(account.bankName);

  return (
    <motion.div
      whileHover={{ y: -3 }}
      transition={{ duration: 0.2 }}
      onClick={onSelect}
      role={onSelect ? 'button' : undefined}
      tabIndex={onSelect ? 0 : undefined}
      onKeyDown={
        onSelect
          ? (e) => {
              if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                onSelect();
              }
            }
          : undefined
      }
      className={`group relative overflow-hidden rounded-2xl bg-gradient-to-br ${accent.gradient} p-5 text-white shadow-card transition-all ${
        onSelect ? 'cursor-pointer focus:outline-none focus:ring-4 focus:ring-brand-500/30' : ''
      } ${selected ? 'ring-4 ring-brand-500 ring-offset-2 ring-offset-[#F6F8FC]' : ''}`}
    >
      {/* Decorative subtle rings */}
      <div className="pointer-events-none absolute -right-10 -top-10 h-32 w-32 rounded-full bg-white/10" />
      <div className="pointer-events-none absolute -bottom-12 -left-8 h-28 w-28 rounded-full bg-white/5" />

      <div className="relative flex items-start justify-between">
        <div className="flex items-center gap-2.5">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-white/15 backdrop-blur-sm">
            <Landmark className="h-4.5 w-4.5 text-white" />
          </div>
          <div>
            <p className="text-sm font-bold tracking-tight">{account.bankName}</p>
            <p className="text-[11px] font-medium text-white/70">Simulated Linked Account</p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <span
            className={`inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide ${accent.badge}`}
          >
            <ShieldCheck className="h-3 w-3" />
            {account.status}
          </span>
          {selected && (
            <span className="flex h-6 w-6 items-center justify-center rounded-full bg-white text-brand-700 shadow">
              <Check className="h-3.5 w-3.5" strokeWidth={3} />
            </span>
          )}
        </div>
      </div>

      <div className="relative mt-6">
        <p className="font-mono text-sm tracking-[0.2em] text-white/85">
          {account.maskedAccountNumber}
        </p>
        <div className="mt-4 flex items-end justify-between gap-2">
          <div>
            <p className="text-[10px] font-medium uppercase tracking-wider text-white/60">
              Account Holder
            </p>
            <p className="mt-0.5 text-sm font-semibold">{account.accountHolder}</p>
          </div>
          <div className="text-right">
            <p className="text-[10px] font-medium uppercase tracking-wider text-white/60">
              Available Balance
            </p>
            <p className="mt-0.5 text-lg font-bold tabular-nums">
              {formatCurrency(account.balance)}
            </p>
          </div>
        </div>
      </div>

      {footer && (
        <div className="relative mt-4 border-t border-white/15 pt-3.5">{footer}</div>
      )}
    </motion.div>
  );
}
