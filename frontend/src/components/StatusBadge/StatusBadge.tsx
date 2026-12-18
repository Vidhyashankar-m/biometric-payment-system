import { CheckCircle2, ShieldAlert, XCircle } from 'lucide-react';

interface StatusBadgeProps {
  status: 'SUCCESS' | 'FAILED';
  isAuditPlaceholder?: boolean;
}

export function StatusBadge({ status, isAuditPlaceholder = false }: StatusBadgeProps) {
  if (isAuditPlaceholder) {
    return (
      <span className="inline-flex items-center gap-1.5 rounded-full border border-amber-200 bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-800">
        <ShieldAlert className="h-3.5 w-3.5 text-amber-600" />
        Auth Audit — No Charge
      </span>
    );
  }

  if (status === 'SUCCESS') {
    return (
      <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
        <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600" />
        Success
      </span>
    );
  }

  return (
    <span className="inline-flex items-center gap-1.5 rounded-full border border-rose-200 bg-rose-50 px-2.5 py-0.5 text-xs font-semibold text-rose-700">
      <XCircle className="h-3.5 w-3.5 text-rose-600" />
      Failed
    </span>
  );
}
