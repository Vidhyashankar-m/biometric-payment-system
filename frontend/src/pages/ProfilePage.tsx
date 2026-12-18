import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Fingerprint, Landmark, Lock, LogOut, Mail, ShieldCheck, User } from 'lucide-react';
import { authService } from '../services/authService';
import { toApiError } from '../services/apiClient';
import type { ProfileResponse } from '../types/api';
import { formatDateTime } from '../utils/formatters';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function ProfilePage() {
  const [profile, setProfile] = useState<ProfileResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const { logout } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  useEffect(() => {
    const load = async () => {
      try {
        const data = await authService.getProfile();
        setProfile(data);
      } catch (err) {
        setError(toApiError(err).message);
      } finally {
        setLoading(false);
      }
    };
    void load();
  }, []);

  const handleLogout = async () => {
    await logout();
    showToast('info', 'Signed out', 'Your server-side session token has been revoked.');
    navigate('/');
  };

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div>
        <p className="text-xs font-bold uppercase tracking-widest text-brand-600">Account</p>
        <h1 className="mt-1 text-2xl font-extrabold tracking-tight text-navy-900">
          Profile &amp; Security
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          Sensitive salts, hashes, UPI PINs, and DB credentials are never exposed to the browser.
        </p>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="card-surface h-64 animate-pulse bg-slate-100" />
      ) : profile ? (
        <div className="space-y-5">
          <div className="card-surface p-6 sm:p-8">
            <div className="flex flex-col items-start justify-between gap-4 sm:flex-row sm:items-center">
              <div className="flex items-center gap-4">
                <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-gradient-to-br from-brand-500 to-accent-600 text-2xl font-extrabold text-white shadow">
                  {profile.user.name.charAt(0).toUpperCase()}
                </div>
                <div>
                  <h2 className="text-xl font-bold text-navy-900">{profile.user.name}</h2>
                  <p className="text-sm text-slate-500">User ID #{profile.user.userId}</p>
                </div>
              </div>
              <button type="button" onClick={handleLogout} className="btn-secondary text-rose-700 hover:bg-rose-50 hover:border-rose-200">
                <LogOut className="h-4 w-4" />
                Sign Out
              </button>
            </div>

            <dl className="mt-6 grid gap-4 border-t border-slate-100 pt-6 sm:grid-cols-2">
              <div className="flex items-center gap-3 rounded-xl bg-slate-50 p-4">
                <Mail className="h-5 w-5 text-brand-600" />
                <div>
                  <dt className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                    Registered Email
                  </dt>
                  <dd className="text-sm font-semibold text-navy-900">{profile.user.email}</dd>
                </div>
              </div>

              <div className="flex items-center gap-3 rounded-xl bg-slate-50 p-4">
                <User className="h-5 w-5 text-brand-600" />
                <div>
                  <dt className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                    Member Since
                  </dt>
                  <dd className="text-sm font-semibold text-navy-900">
                    {formatDateTime(profile.user.createdAt)}
                  </dd>
                </div>
              </div>

              <div className="flex items-center gap-3 rounded-xl bg-emerald-50/80 p-4">
                <Fingerprint className="h-5 w-5 text-emerald-600" />
                <div>
                  <dt className="text-[11px] font-semibold uppercase tracking-wider text-emerald-700">
                    Biometric Enrollment
                  </dt>
                  <dd className="text-sm font-semibold text-emerald-900">
                    {profile.biometricEnrolled ? 'Enrolled (Salted Hash)' : 'Not Enrolled'}
                  </dd>
                </div>
              </div>

              <div className="flex items-center gap-3 rounded-xl bg-violet-50/80 p-4">
                <Landmark className="h-5 w-5 text-accent-600" />
                <div>
                  <dt className="text-[11px] font-semibold uppercase tracking-wider text-accent-600">
                    Linked Bank Accounts
                  </dt>
                  <dd className="text-sm font-semibold text-navy-900">
                    {profile.linkedAccountCount}{' '}
                    {profile.linkedAccountCount === 1 ? 'account' : 'accounts'}
                  </dd>
                </div>
              </div>
            </dl>
          </div>

          <div className="card-surface p-6">
            <div className="flex items-center gap-2 text-navy-900">
              <ShieldCheck className="h-5 w-5 text-emerald-600" />
              <h3 className="text-base font-bold">Educational Security Architecture</h3>
            </div>
            <ul className="mt-4 space-y-2.5 text-sm text-slate-600">
              <li className="flex items-start gap-2.5">
                <Lock className="mt-0.5 h-4 w-4 shrink-0 text-brand-600" />
                <span>
                  Biometric templates use per-user 16-byte <code className="font-mono text-xs">SecureRandom</code> salts
                  with SHA-256 and constant-time comparison (simulation only — not production
                  biometric matching).
                </span>
              </li>
              <li className="flex items-start gap-2.5">
                <Lock className="mt-0.5 h-4 w-4 shrink-0 text-brand-600" />
                <span>
                  UPI PINs use <code className="font-mono text-xs">PBKDF2WithHmacSHA256</code> (100,000 iterations,
                  256-bit key) with temporary <code className="font-mono text-xs">char[]</code> wiping.
                </span>
              </li>
              <li className="flex items-start gap-2.5">
                <Lock className="mt-0.5 h-4 w-4 shrink-0 text-brand-600" />
                <span>
                  Sessions use opaque 256-bit Base64URL tokens in an in-memory server map with a
                  30-minute expiration and immediate revocation on logout.
                </span>
              </li>
              <li className="flex items-start gap-2.5">
                <Lock className="mt-0.5 h-4 w-4 shrink-0 text-brand-600" />
                <span>
                  No raw biometric inputs, salts, hashes, UPI PINs, or database passwords are
                  stored in browser storage or returned by the API.
                </span>
              </li>
            </ul>
            <p className="mt-4 rounded-xl border border-amber-200 bg-amber-50 px-4 py-2.5 text-xs font-medium text-amber-800">
              {profile.simulationNotice}
            </p>
          </div>
        </div>
      ) : null}
    </div>
  );
}
