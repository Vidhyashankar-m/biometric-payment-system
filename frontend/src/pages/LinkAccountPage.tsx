import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { motion } from 'framer-motion';
import { ArrowLeft, Check, Eye, EyeOff, Landmark, PlusCircle, ShieldCheck } from 'lucide-react';
import { accountService } from '../services/accountService';
import { toApiError } from '../services/apiClient';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { linkAccountSchema } from '../utils/validators';

type LinkAccountFormValues = z.infer<typeof linkAccountSchema>;

const PRESET_BANKS = [
  { name: 'SBI', tag: 'State Bank of India', color: 'from-blue-700 to-blue-900' },
  { name: 'HDFC Bank', tag: 'Simulated Retail', color: 'from-indigo-700 to-navy-900' },
  { name: 'ICICI Bank', tag: 'Simulated Savings', color: 'from-rose-800 to-navy-900' },
  { name: 'Axis Bank', tag: 'Simulated Current', color: 'from-fuchsia-800 to-navy-900' },
  { name: 'Custom Bank', tag: 'Enter any name', color: 'from-slate-700 to-navy-900' },
];

export function LinkAccountPage() {
  const { user } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [selectedPreset, setSelectedPreset] = useState<string>('SBI');
  const [showPin, setShowPin] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors },
  } = useForm<LinkAccountFormValues>({
    resolver: zodResolver(linkAccountSchema),
    defaultValues: {
      bankName: 'SBI',
      accountHolder: user?.name ?? '',
      last4Digits: '',
      initialBalance: '5000.00',
      upiPin: '',
    },
  });

  const choosePreset = (bankName: string) => {
    setSelectedPreset(bankName);
    setValue('bankName', bankName === 'Custom Bank' ? '' : bankName, { shouldValidate: true });
  };

  const onSubmit = async (values: LinkAccountFormValues) => {
    setServerError(null);
    setIsSubmitting(true);
    try {
      const created = await accountService.linkAccount({
        bankName: values.bankName.trim(),
        accountHolder: values.accountHolder.trim(),
        last4Digits: values.last4Digits.trim(),
        initialBalance: Number(values.initialBalance),
        upiPin: values.upiPin,
      });
      // Immediately wipe raw UPI PIN from form memory
      setValue('upiPin', '');
      showToast(
        'success',
        'Bank account linked',
        `${created.bankName} (${created.maskedAccountNumber}) saved to MySQL.`
      );
      navigate('/accounts');
    } catch (err) {
      setServerError(toApiError(err).message);
      setValue('upiPin', '');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <Link
            to="/accounts"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 transition hover:text-navy-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to My Accounts
          </Link>
          <h1 className="mt-2 text-2xl font-extrabold tracking-tight text-navy-900">
            Link Simulated Bank Account
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Only the last 4 digits and a salted PBKDF2 hash of your simulated UPI PIN are stored.
          </p>
        </div>
      </div>

      {/* Preset Bank Selector */}
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
        {PRESET_BANKS.map((bank) => {
          const active = selectedPreset === bank.name;
          return (
            <button
              key={bank.name}
              type="button"
              onClick={() => choosePreset(bank.name)}
              className={`relative flex flex-col items-start rounded-2xl border p-4 text-left transition ${
                active
                  ? 'border-brand-500 bg-brand-50/70 ring-2 ring-brand-500/20'
                  : 'border-slate-200 bg-white hover:border-slate-300 hover:bg-slate-50'
              }`}
            >
              <div
                className={`flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br ${bank.color} text-white`}
              >
                <Landmark className="h-4 w-4" />
              </div>
              <p className="mt-3 text-sm font-bold text-navy-900">{bank.name}</p>
              <p className="text-[11px] text-slate-500">{bank.tag}</p>
              {active && (
                <span className="absolute right-3 top-3 flex h-5 w-5 items-center justify-center rounded-full bg-brand-600 text-white">
                  <Check className="h-3 w-3" strokeWidth={3} />
                </span>
              )}
            </button>
          );
        })}
      </div>

      <motion.div
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        className="card-surface p-6 sm:p-8"
      >
        {serverError && (
          <div className="mb-5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            {serverError}
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} className="grid gap-5 sm:grid-cols-2" noValidate>
          <div>
            <label htmlFor="bankName" className="mb-1.5 block text-sm font-semibold text-navy-900">
              Bank Name
            </label>
            <input
              id="bankName"
              type="text"
              placeholder="e.g., Kotak Mahindra Bank"
              className="input-field"
              {...register('bankName')}
            />
            {errors.bankName && (
              <p className="mt-1 text-xs font-medium text-rose-600">{errors.bankName.message}</p>
            )}
          </div>

          <div>
            <label
              htmlFor="accountHolder"
              className="mb-1.5 block text-sm font-semibold text-navy-900"
            >
              Account Holder Name
            </label>
            <input
              id="accountHolder"
              type="text"
              placeholder="Full name on account"
              className="input-field"
              {...register('accountHolder')}
            />
            {errors.accountHolder && (
              <p className="mt-1 text-xs font-medium text-rose-600">
                {errors.accountHolder.message}
              </p>
            )}
          </div>

          <div>
            <label
              htmlFor="last4Digits"
              className="mb-1.5 block text-sm font-semibold text-navy-900"
            >
              Last 4 Digits of Account Number
            </label>
            <input
              id="last4Digits"
              type="text"
              inputMode="numeric"
              maxLength={4}
              placeholder="e.g., 4582"
              className="input-field font-mono tracking-widest"
              {...register('last4Digits')}
            />
            <p className="mt-1 text-[11px] text-slate-500">
              Full account numbers are never collected or stored.
            </p>
            {errors.last4Digits && (
              <p className="mt-1 text-xs font-medium text-rose-600">{errors.last4Digits.message}</p>
            )}
          </div>

          <div>
            <label
              htmlFor="initialBalance"
              className="mb-1.5 block text-sm font-semibold text-navy-900"
            >
              Initial Simulated Balance (₹)
            </label>
            <input
              id="initialBalance"
              type="text"
              inputMode="decimal"
              placeholder="5000.00"
              className="input-field font-mono"
              {...register('initialBalance')}
            />
            {errors.initialBalance && (
              <p className="mt-1 text-xs font-medium text-rose-600">
                {errors.initialBalance.message}
              </p>
            )}
          </div>

          <div className="sm:col-span-2">
            <label htmlFor="upiPin" className="mb-1.5 block text-sm font-semibold text-navy-900">
              Simulated UPI PIN (4–6 numeric digits)
            </label>
            <div className="relative max-w-sm">
              <input
                id="upiPin"
                type={showPin ? 'text' : 'password'}
                inputMode="numeric"
                maxLength={6}
                autoComplete="new-password"
                placeholder="••••"
                className="input-field pr-11 font-mono tracking-[0.35em]"
                {...register('upiPin')}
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
            {errors.upiPin && (
              <p className="mt-1 text-xs font-medium text-rose-600">{errors.upiPin.message}</p>
            )}
          </div>

          <div className="flex flex-col justify-between gap-4 rounded-xl border border-slate-100 bg-slate-50 px-4 py-3 sm:col-span-2 sm:flex-row sm:items-center">
            <div className="flex items-center gap-2.5 text-xs text-slate-600">
              <ShieldCheck className="h-4.5 w-4.5 shrink-0 text-emerald-600" />
              <span>
                PIN hashed with <code className="font-mono">PBKDF2WithHmacSHA256</code> (100,000
                iterations + unique salt).
              </span>
            </div>
            <button type="submit" disabled={isSubmitting} className="btn-primary shrink-0 px-6">
              <PlusCircle className="h-4 w-4" />
              {isSubmitting ? 'Linking Account...' : 'Link Bank Account'}
            </button>
          </div>
        </form>
      </motion.div>
    </div>
  );
}
