import { Fingerprint } from 'lucide-react';

export function BrandLogo({ dark = false }: { dark?: boolean }) {
  return (
    <div className="flex items-center gap-2.5">
      <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-brand-500 to-accent-600 shadow-sm">
        <Fingerprint className="h-5 w-5 text-white" strokeWidth={2} />
      </div>
      <div className="leading-tight">
        <span
          className={`block text-base font-extrabold tracking-tight ${
            dark ? 'text-white' : 'text-navy-900'
          }`}
        >
          Bio<span className="text-brand-500">Pay</span>
        </span>
        <span
          className={`block text-[10px] font-semibold uppercase tracking-widest ${
            dark ? 'text-slate-400' : 'text-slate-500'
          }`}
        >
          Biometric Vault
        </span>
      </div>
    </div>
  );
}
