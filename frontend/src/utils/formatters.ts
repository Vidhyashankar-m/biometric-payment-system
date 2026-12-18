export function formatCurrency(amount: number | null | undefined): string {
  if (amount === null || amount === undefined || Number.isNaN(Number(amount))) {
    return '₹0.00';
  }
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(Number(amount));
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return '—';
  const normalized = iso.includes('T') ? iso : iso.replace(' ', 'T');
  const date = new Date(normalized);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
  }).format(date);
}

export function formatMonthLabel(yyyyMm: string): string {
  const [year, month] = yyyyMm.split('-');
  const date = new Date(Number(year), Number(month) - 1, 1);
  if (Number.isNaN(date.getTime())) return yyyyMm;
  return new Intl.DateTimeFormat('en-IN', { month: 'short', year: 'numeric' }).format(date);
}

export function humanizeFailureReason(reason: string | null | undefined): string {
  switch (reason) {
    case 'INVALID_BIOMETRIC':
      return 'Biometric authentication failed';
    case 'INVALID_UPI_PIN':
      return 'Incorrect UPI PIN entered';
    case 'INSUFFICIENT_BALANCE':
      return 'Insufficient account balance';
    case 'ACCOUNT_NOT_FOUND':
      return 'Bank account not found or unauthorized';
    case 'SYSTEM_ERROR':
      return 'System error — transaction rolled back';
    default:
      return reason ? reason.replace(/_/g, ' ') : '—';
  }
}

export function generateIdempotencyKey(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return 'pay-' + Date.now() + '-' + Math.random().toString(36).slice(2, 12);
}

export function getBankAccent(bankName: string): {
  gradient: string;
  badge: string;
  initials: string;
} {
  const name = bankName.toLowerCase();
  if (name.includes('sbi') || name.includes('state bank')) {
    return {
      gradient: 'from-[#0B1F4D] via-[#12367A] to-[#1D4ED8]',
      badge: 'bg-blue-500/20 text-blue-100 border-blue-400/30',
      initials: 'SBI',
    };
  }
  if (name.includes('hdfc')) {
    return {
      gradient: 'from-[#0E1A35] via-[#1A2D5A] to-[#2B4380]',
      badge: 'bg-indigo-500/20 text-indigo-100 border-indigo-400/30',
      initials: 'HDFC',
    };
  }
  if (name.includes('icici')) {
    return {
      gradient: 'from-[#2A1424] via-[#4D1E31] to-[#8C2D2D]',
      badge: 'bg-orange-500/20 text-orange-100 border-orange-400/30',
      initials: 'ICICI',
    };
  }
  if (name.includes('axis')) {
    return {
      gradient: 'from-[#2B0D24] via-[#5A1846] to-[#8B1E5C]',
      badge: 'bg-fuchsia-500/20 text-fuchsia-100 border-fuchsia-400/30',
      initials: 'AXIS',
    };
  }
  const clean = bankName.trim().slice(0, 4).toUpperCase() || 'BANK';
  return {
    gradient: 'from-navy-950 via-navy-800 to-accent-600',
    badge: 'bg-violet-500/20 text-violet-100 border-violet-400/30',
    initials: clean,
  };
}
