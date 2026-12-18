import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { motion } from 'framer-motion';
import { ArrowLeft, Eye, EyeOff, LockKeyhole } from 'lucide-react';
import { BrandLogo } from '../components/Navbar/BrandLogo';
import {
  FingerprintScanner,
  type ScannerState,
} from '../components/FingerprintScanner/FingerprintScanner';
import { authService } from '../services/authService';
import { toApiError } from '../services/apiClient';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { loginSchema } from '../utils/validators';

type LoginFormValues = z.infer<typeof loginSchema>;

export function LoginPage() {
  const [scannerState, setScannerState] = useState<ScannerState>('idle');
  const [progress, setProgress] = useState(0);
  const [showBio, setShowBio] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const { setAuthenticatedUser } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = (location.state as { from?: string } | null)?.from || '/dashboard';

  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { identifier: '', biometricTemplate: '' },
  });

  const onSubmit = async (values: LoginFormValues) => {
    setServerError(null);
    setIsSubmitting(true);
    setScannerState('scanning');
    setProgress(40);

    try {
      // Visual scan feedback while backend verifies salted biometric hash
      await new Promise((r) => window.setTimeout(r, 450));
      setProgress(75);
      const response = await authService.login({
        identifier: values.identifier,
        biometricTemplate: values.biometricTemplate,
      });
      setProgress(100);
      setScannerState('success');
      // Immediately clear raw biometric template from component state
      setValue('biometricTemplate', '');
      setAuthenticatedUser(response.user);
      showToast('success', 'Authentication verified', `Welcome back, ${response.user.name}.`);
      window.setTimeout(() => navigate(redirectTo, { replace: true }), 550);
    } catch (err) {
      const apiErr = toApiError(err);
      setScannerState('error');
      setProgress(0);
      setServerError(apiErr.message);
      setValue('biometricTemplate', '');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#F6F8FC]">
      <header className="border-b border-slate-200/70 bg-white">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6">
          <Link to="/">
            <BrandLogo />
          </Link>
          <Link to="/" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-navy-900">
            <ArrowLeft className="h-4 w-4" />
            Back to Home
          </Link>
        </div>
      </header>

      <main className="mx-auto flex w-full max-w-md flex-1 items-center px-4 py-10">
        <motion.div
          initial={{ opacity: 0, y: 16 }}
          animate={{ opacity: 1, y: 0 }}
          className="card-surface w-full p-8 shadow-elevated"
        >
          <div className="text-center">
            <h1 className="text-2xl font-extrabold tracking-tight text-navy-900">
              Biometric Sign In
            </h1>
            <p className="mt-1.5 text-sm text-slate-500">
              Verified by the Java backend using your registered biometric hash.
            </p>
          </div>

          <div className="my-6 rounded-2xl border border-slate-100 bg-slate-50/80 py-6">
            <FingerprintScanner
              state={scannerState}
              progress={progress}
              compact
              label={
                scannerState === 'success'
                  ? 'Identity Verified'
                  : scannerState === 'error'
                  ? 'Verification Failed'
                  : scannerState === 'scanning'
                  ? 'Verifying with Java Backend...'
                  : 'Ready to Authenticate'
              }
              sublabel="Opaque session token expires in 30 minutes."
            />
          </div>

          {serverError && (
            <div className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              {serverError}
            </div>
          )}

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
            <div>
              <label
                htmlFor="identifier"
                className="mb-1.5 block text-sm font-semibold text-navy-900"
              >
                Email Address or User ID
              </label>
              <input
                id="identifier"
                type="text"
                placeholder="alice@example.com or 1"
                className="input-field"
                {...register('identifier')}
              />
              {errors.identifier && (
                <p className="mt-1 text-xs font-medium text-rose-600">{errors.identifier.message}</p>
              )}
            </div>

            <div>
              <label
                htmlFor="biometricTemplate"
                className="mb-1.5 block text-sm font-semibold text-navy-900"
              >
                Simulated Biometric Input
              </label>
              <div className="relative">
                <input
                  id="biometricTemplate"
                  type={showBio ? 'text' : 'password'}
                  autoComplete="off"
                  placeholder="Enter your enrolled template ID"
                  className="input-field pr-11 font-mono"
                  {...register('biometricTemplate')}
                />
                <button
                  type="button"
                  onClick={() => setShowBio((prev) => !prev)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                  aria-label={showBio ? 'Hide biometric input' : 'Show biometric input'}
                >
                  {showBio ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
              {errors.biometricTemplate && (
                <p className="mt-1 text-xs font-medium text-rose-600">
                  {errors.biometricTemplate.message}
                </p>
              )}
            </div>

            <button type="submit" disabled={isSubmitting} className="btn-primary w-full py-3">
              <LockKeyhole className="h-4 w-4" />
              {isSubmitting ? 'Authenticating...' : 'Start Scan & Sign In'}
            </button>
          </form>

          <p className="mt-6 text-center text-xs text-slate-500">
            New here?{' '}
            <Link to="/register" className="font-semibold text-brand-600 hover:underline">
              Enroll a new biometric profile
            </Link>
          </p>
        </motion.div>
      </main>
    </div>
  );
}
