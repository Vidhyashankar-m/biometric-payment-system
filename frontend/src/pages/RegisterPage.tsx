import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { motion } from 'framer-motion';
import { ArrowLeft, ArrowRight, Eye, EyeOff, ShieldCheck } from 'lucide-react';
import { BrandLogo } from '../components/Navbar/BrandLogo';
import {
  FingerprintScanner,
  type ScannerState,
} from '../components/FingerprintScanner/FingerprintScanner';
import { authService } from '../services/authService';
import { toApiError } from '../services/apiClient';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { registerSchema } from '../utils/validators';

type RegisterFormValues = z.infer<typeof registerSchema>;

export function RegisterPage() {
  const [scannerState, setScannerState] = useState<ScannerState>('idle');
  const [progress, setProgress] = useState(0);
  const [showBio, setShowBio] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const { setAuthenticatedUser } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const {
    register,
    handleSubmit,
    watch,
    setValue,
    formState: { errors },
  } = useForm<RegisterFormValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: { name: '', email: '', biometricTemplate: '' },
  });

  const bioValue = watch('biometricTemplate');

  const runEnrollmentScanAnimation = () => {
    setServerError(null);
    if (!bioValue || bioValue.trim().length < 3) {
      setServerError('Enter a simulated fingerprint ID (at least 3 characters) before scanning.');
      return;
    }
    setScannerState('scanning');
    setProgress(15);
    const interval = window.setInterval(() => {
      setProgress((prev) => {
        if (prev >= 100) {
          window.clearInterval(interval);
          setScannerState('ready');
          return 100;
        }
        return prev + 25;
      });
    }, 220);
  };

  const onSubmit = async (values: RegisterFormValues) => {
    setServerError(null);
    setIsSubmitting(true);
    setScannerState('scanning');
    setProgress(65);
    try {
      const response = await authService.register({
        name: values.name,
        email: values.email,
        biometricTemplate: values.biometricTemplate,
      });
      setProgress(100);
      setScannerState('success');
      // Immediately clear raw biometric template from form state
      setValue('biometricTemplate', '');
      setAuthenticatedUser(response.user);
      showToast(
        'success',
        'Biometric profile created',
        `Welcome ${response.user.name}! Your User ID is #${response.user.userId}.`
      );
      window.setTimeout(() => navigate('/dashboard'), 650);
    } catch (err) {
      const apiErr = toApiError(err);
      setScannerState('error');
      setServerError(apiErr.message);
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

      <main className="mx-auto flex w-full max-w-5xl flex-1 items-center px-4 py-10 sm:px-6">
        <motion.div
          initial={{ opacity: 0, y: 16 }}
          animate={{ opacity: 1, y: 0 }}
          className="grid w-full overflow-hidden rounded-3xl border border-slate-200/80 bg-white shadow-elevated lg:grid-cols-12"
        >
          {/* Left Panel: Animated Fingerprint Scanner */}
          <div className="flex flex-col items-center justify-between bg-navy-900 p-8 text-white lg:col-span-5">
            <div className="w-full">
              <span className="inline-flex items-center gap-1.5 rounded-full bg-white/10 px-3 py-1 text-[11px] font-semibold text-blue-200">
                <ShieldCheck className="h-3.5 w-3.5" />
                Educational Simulation
              </span>
              <h1 className="mt-4 text-2xl font-extrabold tracking-tight">
                Enroll your biometric identity
              </h1>
              <p className="mt-2 text-sm leading-relaxed text-slate-300">
                Your simulated fingerprint string is salted and hashed with SHA-256 on the Java
                backend. The raw template is never persisted.
              </p>
            </div>

            <div className="my-8 w-full rounded-2xl border border-white/10 bg-white p-6">
              <FingerprintScanner
                state={scannerState}
                progress={progress}
                compact
                label={
                  scannerState === 'success'
                    ? 'Enrollment Stored in MySQL'
                    : scannerState === 'ready'
                    ? 'Ready to Register'
                    : scannerState === 'scanning'
                    ? 'Simulating Biometric Scan...'
                    : scannerState === 'error'
                    ? 'Enrollment Failed'
                    : 'Fingerprint Preview'
                }
                sublabel={
                  scannerState === 'ready'
                    ? 'Click "Create Account & Enroll" to save securely in Java/MySQL.'
                    : 'Enter your simulated fingerprint ID on the right.'
                }
                buttonLabel="Preview Scan"
                onScanClick={runEnrollmentScanAnimation}
                disabled={isSubmitting}
              />
            </div>

            <p className="w-full text-[11px] text-slate-400">
              Already enrolled?{' '}
              <Link to="/login" className="font-semibold text-brand-300 hover:underline">
                Sign in with biometric
              </Link>
            </p>
          </div>

          {/* Right Panel: Form */}
          <div className="p-8 sm:p-10 lg:col-span-7">
            <h2 className="text-xl font-bold text-navy-900">Create Account</h2>
            <p className="mt-1 text-sm text-slate-500">
              Register directly in MySQL via <code className="font-mono text-xs">/api/auth/register</code>.
            </p>

            {serverError && (
              <div className="mt-5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                {serverError}
              </div>
            )}

            <form onSubmit={handleSubmit(onSubmit)} className="mt-6 space-y-5" noValidate>
              <div>
                <label htmlFor="name" className="mb-1.5 block text-sm font-semibold text-navy-900">
                  Full Name
                </label>
                <input
                  id="name"
                  type="text"
                  placeholder="e.g., Priya Nair"
                  className="input-field"
                  {...register('name')}
                />
                {errors.name && (
                  <p className="mt-1.5 text-xs font-medium text-rose-600">{errors.name.message}</p>
                )}
              </div>

              <div>
                <label htmlFor="email" className="mb-1.5 block text-sm font-semibold text-navy-900">
                  Email Address
                </label>
                <input
                  id="email"
                  type="email"
                  placeholder="priya@example.com"
                  className="input-field"
                  {...register('email')}
                />
                {errors.email && (
                  <p className="mt-1.5 text-xs font-medium text-rose-600">{errors.email.message}</p>
                )}
              </div>

              <div>
                <label
                  htmlFor="biometricTemplate"
                  className="mb-1.5 block text-sm font-semibold text-navy-900"
                >
                  Simulated Fingerprint ID
                </label>
                <div className="relative">
                  <input
                    id="biometricTemplate"
                    type={showBio ? 'text' : 'password'}
                    autoComplete="off"
                    placeholder="e.g., FP_PRIYA_2026"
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
                <p className="mt-1.5 text-xs text-slate-500">
                  Remember this string — you will use it for biometric login and checkout scans.
                </p>
                {errors.biometricTemplate && (
                  <p className="mt-1 text-xs font-medium text-rose-600">
                    {errors.biometricTemplate.message}
                  </p>
                )}
              </div>

              <button type="submit" disabled={isSubmitting} className="btn-primary w-full py-3">
                {isSubmitting ? 'Enrolling with Backend...' : 'Create Account & Enroll'}
                <ArrowRight className="h-4 w-4" />
              </button>
            </form>
          </div>
        </motion.div>
      </main>
    </div>
  );
}
