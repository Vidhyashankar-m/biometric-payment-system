import { motion, useReducedMotion } from 'framer-motion';
import { CheckCircle2, Fingerprint, XCircle } from 'lucide-react';

export type ScannerState = 'idle' | 'scanning' | 'ready' | 'success' | 'error';

interface FingerprintScannerProps {
  state: ScannerState;
  progress?: number;
  label?: string;
  sublabel?: string;
  onScanClick?: () => void;
  buttonLabel?: string;
  disabled?: boolean;
  compact?: boolean;
}

export function FingerprintScanner({
  state,
  progress = 0,
  label,
  sublabel,
  onScanClick,
  buttonLabel = 'Start Scan',
  disabled = false,
  compact = false,
}: FingerprintScannerProps) {
  const prefersReducedMotion = useReducedMotion();

  const ringColor =
    state === 'success'
      ? 'border-emerald-400/70 bg-emerald-500/10'
      : state === 'error'
      ? 'border-rose-400/70 bg-rose-500/10'
      : state === 'scanning'
      ? 'border-brand-400 bg-brand-500/10'
      : state === 'ready'
      ? 'border-accent-500/60 bg-accent-500/10'
      : 'border-slate-300 bg-slate-100/80';

  const iconColor =
    state === 'success'
      ? 'text-emerald-600'
      : state === 'error'
      ? 'text-rose-600'
      : state === 'scanning'
      ? 'text-brand-600'
      : state === 'ready'
      ? 'text-accent-600'
      : 'text-slate-500';

  const padSize = compact ? 'h-28 w-28' : 'h-36 w-36';
  const iconSize = compact ? 'h-14 w-14' : 'h-20 w-20';

  return (
    <div className="flex flex-col items-center text-center">
      <div className="relative flex items-center justify-center">
        {/* Subtle pulsing halo while scanning */}
        {state === 'scanning' && !prefersReducedMotion && (
          <>
            <motion.span
              className="absolute inset-0 rounded-full border-2 border-brand-500/40"
              initial={{ scale: 0.9, opacity: 0.8 }}
              animate={{ scale: 1.35, opacity: 0 }}
              transition={{ duration: 1.4, repeat: Infinity, ease: 'easeOut' }}
            />
            <motion.span
              className="absolute inset-0 rounded-full border border-accent-500/40"
              initial={{ scale: 0.95, opacity: 0.7 }}
              animate={{ scale: 1.22, opacity: 0 }}
              transition={{ duration: 1.4, delay: 0.35, repeat: Infinity, ease: 'easeOut' }}
            />
          </>
        )}

        <motion.div
          animate={
            state === 'scanning' && !prefersReducedMotion
              ? { scale: [1, 1.03, 1] }
              : { scale: 1 }
          }
          transition={{ duration: 1.2, repeat: state === 'scanning' ? Infinity : 0 }}
          className={`relative flex ${padSize} items-center justify-center overflow-hidden rounded-full border-2 transition-colors duration-300 ${ringColor}`}
        >
          {/* Animated scanning beam */}
          {state === 'scanning' && !prefersReducedMotion && (
            <motion.div
              aria-hidden="true"
              className="pointer-events-none absolute inset-x-0 h-1 bg-gradient-to-r from-transparent via-brand-500 to-transparent shadow-[0_0_16px_rgba(46,102,245,0.9)]"
              initial={{ top: '12%' }}
              animate={{ top: ['12%', '86%', '12%'] }}
              transition={{ duration: 1.6, repeat: Infinity, ease: 'easeInOut' }}
            />
          )}

          {state === 'success' ? (
            <motion.div
              initial={{ scale: 0.6, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
              transition={{ type: 'spring', stiffness: 320, damping: 20 }}
            >
              <CheckCircle2 className={`${iconSize} ${iconColor}`} strokeWidth={1.6} />
            </motion.div>
          ) : state === 'error' ? (
            <motion.div
              initial={{ scale: 0.7, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
            >
              <XCircle className={`${iconSize} ${iconColor}`} strokeWidth={1.6} />
            </motion.div>
          ) : (
            <Fingerprint className={`${iconSize} ${iconColor} transition-colors`} strokeWidth={1.4} />
          )}
        </motion.div>
      </div>

      {/* Progress bar while scanning */}
      {state === 'scanning' && (
        <div className="mt-4 w-48 overflow-hidden rounded-full bg-slate-200">
          <motion.div
            className="h-1.5 rounded-full bg-gradient-to-r from-brand-500 to-accent-500"
            initial={{ width: '0%' }}
            animate={{ width: `${Math.min(100, Math.max(8, progress))}%` }}
            transition={{ duration: 0.25 }}
          />
        </div>
      )}

      {label && (
        <p className="mt-3.5 text-sm font-semibold text-navy-900">{label}</p>
      )}
      {sublabel && (
        <p className="mt-1 max-w-xs text-xs leading-relaxed text-slate-500">{sublabel}</p>
      )}

      {onScanClick && (
        <button
          type="button"
          onClick={onScanClick}
          disabled={disabled || state === 'scanning'}
          className="btn-primary mt-4 px-5"
        >
          <Fingerprint className="h-4 w-4" />
          {state === 'scanning' ? 'Scanning Simulation...' : buttonLabel}
        </button>
      )}
    </div>
  );
}
