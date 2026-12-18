import { Link } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import {
  ArrowRight,
  CheckCircle2,
  Database,
  Fingerprint,
  Landmark,
  Lock,
  ShieldCheck,
  SmartphoneNfc,
  Zap,
} from 'lucide-react';
import { BrandLogo } from '../components/Navbar/BrandLogo';

const features = [
  {
    icon: SmartphoneNfc,
    title: 'Zero Phone or Card Needed',
    description:
      'Complete checkout using your enrolled simulated biometric identity even if your phone battery is dead or wallet is at home.',
  },
  {
    icon: Landmark,
    title: 'Multi-Bank Linking',
    description:
      'Connect SBI, HDFC Bank, ICICI Bank, Axis Bank, or custom simulated accounts under one biometric profile.',
  },
  {
    icon: Lock,
    title: 'Salted Cryptography',
    description:
      'Per-user salted SHA-256 biometric template hashing and PBKDF2WithHmacSHA256 UPI PIN derivation with constant-time comparison.',
  },
  {
    icon: Database,
    title: 'ACID JDBC Transactions',
    description:
      'Row-level locking (SELECT ... FOR UPDATE), atomic balance updates, and rollback protection backed by MySQL 8+ InnoDB.',
  },
];

const steps = [
  {
    number: '01',
    title: 'Enroll Biometric Identity',
    desc: 'Register once with your name, email, and simulated fingerprint template. Only a salted hash is persisted.',
  },
  {
    number: '02',
    title: 'Link Multiple Bank Accounts',
    desc: 'Attach simulated accounts with masked last-4 digits and an individual salted UPI PIN per account.',
  },
  {
    number: '03',
    title: 'Scan & Select Bank at Checkout',
    desc: 'Authenticate with your simulated biometric, choose which linked bank to debit, and enter the payment amount.',
  },
  {
    number: '04',
    title: 'Verify PIN & Settle Atomically',
    desc: 'Java validates biometric, ownership, PIN, and balance inside one JDBC transaction and writes an audit receipt.',
  },
];

export function LandingPage() {
  const prefersReducedMotion = useReducedMotion();

  return (
    <div className="min-h-screen bg-[#F6F8FC] text-navy-900">
      {/* Navbar */}
      <header className="sticky top-0 z-30 border-b border-slate-200/70 bg-white/85 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6 lg:px-8">
          <Link to="/">
            <BrandLogo />
          </Link>
          <nav className="hidden items-center gap-7 text-sm font-medium text-slate-600 md:flex">
            <a href="#features" className="transition hover:text-navy-900">
              Features
            </a>
            <a href="#how-it-works" className="transition hover:text-navy-900">
              How It Works
            </a>
            <a href="#security" className="transition hover:text-navy-900">
              Security
            </a>
          </nav>
          <div className="flex shrink-0 items-center gap-2 sm:gap-2.5">
            <Link to="/login" className="btn-secondary shrink-0 whitespace-nowrap px-3 py-2 text-xs sm:px-4 sm:text-sm">
              Sign In
            </Link>
            <Link to="/register" className="btn-primary shrink-0 whitespace-nowrap px-3 py-2 text-xs sm:px-4 sm:text-sm">
              Get Started
              <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          </div>
        </div>
      </header>

      {/* Hero Section */}
      <section className="relative overflow-hidden bg-navy-950 text-white">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-32 right-0 h-[500px] w-[500px] rounded-full bg-brand-600/20 blur-[120px]"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -bottom-32 left-10 h-[380px] w-[380px] rounded-full bg-accent-600/15 blur-[100px]"
        />

        <div className="relative mx-auto grid max-w-7xl items-center gap-12 px-4 py-20 sm:px-6 lg:grid-cols-12 lg:px-8 lg:py-24">
          <motion.div
            initial={prefersReducedMotion ? false : { opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.55 }}
            className="lg:col-span-7"
          >
            <span className="inline-flex items-center gap-2 rounded-full border border-white/15 bg-white/10 px-3.5 py-1.5 text-xs font-semibold text-blue-100">
              <Zap className="h-3.5 w-3.5 text-brand-400" />
              Educational Simulation — Java 17 + JDBC + MySQL 8+
            </span>

            <h1 className="mt-6 text-4xl font-extrabold leading-[1.1] tracking-tight sm:text-5xl lg:text-6xl">
              Payments Without Cards.
              <br />
              <span className="bg-gradient-to-r from-brand-300 via-blue-200 to-violet-300 bg-clip-text text-transparent">
                Payments Without Phones.
              </span>
            </h1>

            <p className="mt-6 max-w-xl text-base leading-relaxed text-slate-300 sm:text-lg">
              A full-stack multi-bank biometric payment simulation. Enroll a biometric identity
              once, link multiple bank accounts, and authorize atomic payments backed directly by
              Core Java, JDBC transactions, and MySQL.
            </p>

            <div className="mt-8 flex flex-wrap items-center gap-3.5">
              <Link to="/register" className="btn-primary px-6 py-3 text-sm">
                Get Started
                <ArrowRight className="h-4 w-4" />
              </Link>
              <a
                href="#how-it-works"
                className="inline-flex items-center gap-2 rounded-xl border border-white/20 bg-white/5 px-6 py-3 text-sm font-semibold text-white transition hover:bg-white/10"
              >
                Explore How It Works
              </a>
            </div>

            <div className="mt-8 flex flex-wrap items-center gap-x-6 gap-y-2 text-xs text-slate-400">
              <span className="flex items-center gap-1.5">
                <CheckCircle2 className="h-3.5 w-3.5 text-emerald-400" /> Real MySQL 8+ Persistence
              </span>
              <span className="flex items-center gap-1.5">
                <CheckCircle2 className="h-3.5 w-3.5 text-emerald-400" /> Row-Locked ACID Transfers
              </span>
              <span className="flex items-center gap-1.5">
                <CheckCircle2 className="h-3.5 w-3.5 text-emerald-400" /> Simulated Biometrics &amp; Banks
              </span>
            </div>
          </motion.div>

          {/* Animated Biometric Visual Card */}
          <motion.div
            initial={prefersReducedMotion ? false : { opacity: 0, scale: 0.94 }}
            animate={{ opacity: 1, scale: 1 }}
            transition={{ duration: 0.6, delay: 0.1 }}
            className="lg:col-span-5"
          >
            <div className="relative mx-auto max-w-sm rounded-3xl border border-white/15 bg-white/[0.06] p-7 backdrop-blur-xl shadow-2xl">
              <div className="flex items-center justify-between text-xs text-slate-300">
                <span className="font-semibold uppercase tracking-wider text-blue-200">
                  Biometric Checkout
                </span>
                <span className="rounded-full bg-emerald-500/20 px-2.5 py-0.5 font-semibold text-emerald-300">
                  Ready
                </span>
              </div>

              <div className="relative my-8 flex items-center justify-center">
                {!prefersReducedMotion && (
                  <motion.div
                    className="absolute h-44 w-44 rounded-full border border-brand-400/30"
                    animate={{ scale: [0.92, 1.12, 0.92], opacity: [0.4, 0.85, 0.4] }}
                    transition={{ duration: 3, repeat: Infinity, ease: 'easeInOut' }}
                  />
                )}
                <div className="relative flex h-36 w-36 items-center justify-center overflow-hidden rounded-full border-2 border-brand-400/60 bg-navy-900/80 shadow-inner">
                  {!prefersReducedMotion && (
                    <motion.div
                      className="pointer-events-none absolute inset-x-0 h-1 bg-gradient-to-r from-transparent via-brand-400 to-transparent shadow-[0_0_16px_rgba(96,165,250,0.9)]"
                      animate={{ top: ['10%', '88%', '10%'] }}
                      transition={{ duration: 2.2, repeat: Infinity, ease: 'easeInOut' }}
                    />
                  )}
                  <Fingerprint className="h-20 w-20 text-brand-300" strokeWidth={1.3} />
                </div>
              </div>

              <div className="space-y-2.5 rounded-2xl border border-white/10 bg-navy-950/60 p-4 text-xs">
                <div className="flex items-center justify-between text-slate-300">
                  <span>Multi-Bank Profile</span>
                  <span className="font-mono font-semibold text-white">SBI • HDFC • ICICI</span>
                </div>
                <div className="flex items-center justify-between text-slate-300">
                  <span>PIN Protection</span>
                  <span className="font-mono font-semibold text-emerald-300">PBKDF2-SHA256</span>
                </div>
                <div className="flex items-center justify-between text-slate-300">
                  <span>Transaction Mode</span>
                  <span className="font-mono font-semibold text-blue-200">SELECT FOR UPDATE</span>
                </div>
              </div>
            </div>
          </motion.div>
        </div>
      </section>

      {/* Features */}
      <section id="features" className="mx-auto max-w-7xl px-4 py-20 sm:px-6 lg:px-8">
        <div className="max-w-2xl">
          <p className="text-xs font-bold uppercase tracking-widest text-brand-600">
            Architecture Highlights
          </p>
          <h2 className="mt-2 text-3xl font-extrabold tracking-tight text-navy-900">
            Built like a real banking backend. Designed for clear review.
          </h2>
          <p className="mt-3 text-sm leading-relaxed text-slate-600">
            Every action in this interface calls the existing Core Java service layer via an
            embedded REST adapter and persists directly to MySQL 8+.
          </p>
        </div>

        <div className="mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {features.map((item, idx) => {
            const Icon = item.icon;
            return (
              <motion.div
                key={item.title}
                initial={prefersReducedMotion ? false : { opacity: 0, y: 16 }}
                whileInView={{ opacity: 1, y: 0 }}
                viewport={{ once: true, amount: 0.25 }}
                transition={{ duration: 0.4, delay: idx * 0.06 }}
                className="card-surface p-6 transition hover:-translate-y-1 hover:shadow-elevated"
              >
                <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-brand-50 text-brand-600">
                  <Icon className="h-5 w-5" />
                </div>
                <h3 className="mt-4 text-base font-bold text-navy-900">{item.title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-slate-600">{item.description}</p>
              </motion.div>
            );
          })}
        </div>
      </section>

      {/* How It Works */}
      <section id="how-it-works" className="border-y border-slate-200/80 bg-white py-20">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
          <div className="max-w-2xl">
            <p className="text-xs font-bold uppercase tracking-widest text-brand-600">
              End-to-End Payment Flow
            </p>
            <h2 className="mt-2 text-3xl font-extrabold tracking-tight text-navy-900">
              Four verified steps from enrollment to settlement
            </h2>
          </div>

          <div className="mt-12 grid gap-6 md:grid-cols-2 lg:grid-cols-4">
            {steps.map((step) => (
              <div
                key={step.number}
                className="rounded-2xl border border-slate-200/80 bg-[#F6F8FC] p-6"
              >
                <span className="font-mono text-2xl font-extrabold text-brand-600/80">
                  {step.number}
                </span>
                <h3 className="mt-3 text-base font-bold text-navy-900">{step.title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-slate-600">{step.desc}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Security & Privacy */}
      <section id="security" className="mx-auto max-w-7xl px-4 py-20 sm:px-6 lg:px-8">
        <div className="card-surface overflow-hidden bg-gradient-to-br from-navy-900 to-navy-800 p-8 text-white sm:p-12">
          <div className="grid items-center gap-8 lg:grid-cols-12">
            <div className="lg:col-span-8">
              <div className="inline-flex items-center gap-2 rounded-full bg-white/10 px-3 py-1 text-xs font-semibold text-emerald-300">
                <ShieldCheck className="h-4 w-4" />
                Security &amp; Educational Honesty
              </div>
              <h2 className="mt-4 text-3xl font-extrabold tracking-tight">
                Zero raw secrets stored in MySQL or browser storage.
              </h2>
              <p className="mt-3 max-w-2xl text-sm leading-relaxed text-slate-300">
                Biometric templates and UPI PINs are never saved in plain text, never returned in
                API responses, and never kept in localStorage. Only an opaque server-side session
                token sits in <code className="rounded bg-white/10 px-1.5 py-0.5 font-mono text-xs">sessionStorage</code>.
                For production systems, hardware biometric SDKs with liveness detection and
                authorized payment rails would replace this educational simulation.
              </p>
            </div>
            <div className="flex flex-col gap-3 lg:col-span-4 lg:items-end">
              <Link to="/register" className="btn-primary w-full justify-center px-6 py-3 lg:w-auto">
                Create Demo Profile
                <ArrowRight className="h-4 w-4" />
              </Link>
              <Link
                to="/login"
                className="inline-flex w-full items-center justify-center rounded-xl border border-white/20 px-6 py-3 text-sm font-semibold text-white transition hover:bg-white/10 lg:w-auto"
              >
                Sign In With Biometric
              </Link>
            </div>
          </div>
        </div>
      </section>

      {/* Footer */}
      <footer className="border-t border-slate-200 bg-white py-8">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-4 px-4 text-xs text-slate-500 sm:flex-row sm:px-6 lg:px-8">
          <p className="font-semibold text-navy-900">
            Phone-Free &amp; Card-Free Multi-Bank Payment System
          </p>
          <p>Educational Simulation — Biometric Authentication &amp; Bank Accounts Are Simulated</p>
        </div>
      </footer>
    </div>
  );
}
