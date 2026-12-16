import React, { useCallback, useEffect, useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { Capacitor } from '@capacitor/core';
import { motion } from 'framer-motion';
import {
  Building2, Eye, EyeOff, Globe, HelpCircle, ShieldAlert, X
} from 'lucide-react';
import api, { buildApiErrorDiagnostic, executeWithColdStartRecovery, getFriendlyErrorMessage } from '../../api/client';
import campusImage from '../../assets/kishkinda-campus-bg.jpg';
import kishkindaLogo from '../../assets/kishkinda-logo.png';
import { UploadedLogoIcon } from '../../components/ui/Logo';
import { TurnstileWidget } from '../../components/auth/TurnstileWidget';
import { useAuth } from '../../context/AuthContext';
import { useInstitution } from '../../context/InstitutionContext';
import { useToast } from '../../context/ToastContext';

export function LoginPage({ embedded = false, revealActive = true }) {
  const { login } = useAuth();
  const { subdomain, institutionUrl } = useInstitution();
  const isNativeApp = Capacitor.isNativePlatform();
  const { addToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const [identifier, setIdentifier] = useState('');
  const [password, setPassword] = useState('');
  const [showPw, setShowPw] = useState(false);
  const [captchaToken, setCaptchaToken] = useState('');
  const [captchaReset, setCaptchaReset] = useState(0);
  const [configLoading, setConfigLoading] = useState(true);
  const [configError, setConfigError] = useState('');
  const [configDiagnostic, setConfigDiagnostic] = useState(null);
  const [wakeupNotice, setWakeupNotice] = useState('');
  const fallbackSiteKey = (import.meta.env.VITE_TURNSTILE_SITE_KEY || '').trim();
  const [authConfig, setAuthConfig] = useState({
    turnstileEnabled: Boolean(fallbackSiteKey),
    turnstileSiteKey: fallbackSiteKey,
  });
  const [institutionInfo, setInstitutionInfo] = useState({
    displayName: 'Kishkinda University',
    isKishkinda: true,
    portalUrl: '',
  });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [helpOpen, setHelpOpen] = useState(false);

  const loadAuthConfig = useCallback(() => {
    let active = true;
    setConfigLoading(true);
    setConfigError('');
    setConfigDiagnostic(null);
    setWakeupNotice('');

    const controller = new AbortController();
    const slowHintTimer = setTimeout(() => {
      if (active) {
        setWakeupNotice('Connecting to SMART-ATTEND server... Please wait while it wakes up.');
      }
    }, 3500);

    executeWithColdStartRecovery(
      ({ timeout, signal }) => api.get('/public/auth-config', { timeout, signal }),
      {
        maxWaitMs: 240000,
        requestTimeoutMs: 25000,
        healthTimeoutMs: 20000,
        initialBackoffMs: 3000,
        maxBackoffMs: 30000,
        signal: controller.signal,
        onProgress: ({ phase, elapsedMs, nextDelayMs }) => {
          if (!active) return;
          const elapsedSec = Math.max(1, Math.round(elapsedMs / 1000));
          const delaySec = Math.max(1, Math.round(nextDelayMs / 1000));
          if (phase === 'waiting') {
            setWakeupNotice(`Connecting to SMART-ATTEND server... (${elapsedSec}s elapsed, retrying in ${delaySec}s)`);
          } else if (phase === 'probing') {
            setWakeupNotice(`Connecting to SMART-ATTEND server... Checking server health (${elapsedSec}s elapsed).`);
          } else if (phase === 'verifying') {
            setWakeupNotice('Loading security verification...');
          }
        },
      }
    )
      .then((res) => {
        if (!active) return;
        setAuthConfig(res.data);
        setConfigError('');
        setConfigDiagnostic(null);
      })
      .catch((err) => {
        if (!active || controller.signal.aborted || err?.code === 'ERR_CANCELED') return;
        const diagnostic = err?.diagnostic || buildApiErrorDiagnostic(err);
        setConfigDiagnostic(diagnostic);
        setConfigError(diagnostic.networkError || 'Unable to reach backend authentication service.');
      })
      .finally(() => {
        if (!active) return;
        active = false;
        clearTimeout(slowHintTimer);
        setWakeupNotice('');
        setConfigLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
      clearTimeout(slowHintTimer);
    };
  }, []);

  useEffect(() => loadAuthConfig(), [loadAuthConfig]);

  useEffect(() => {
    const query = subdomain ? `?subdomain=${encodeURIComponent(subdomain)}` : '';
    const controller = new AbortController();
    executeWithColdStartRecovery(
      ({ timeout, signal }) => api.get(`/public/institution${query}`, { timeout, signal }),
      { maxWaitMs: 60000, requestTimeoutMs: 15000, initialBackoffMs: 2500, maxBackoffMs: 12000, signal: controller.signal }
    )
      .then((res) => setInstitutionInfo(res.data))
      .catch(() => {});
    return () => controller.abort();
  }, [subdomain]);

  const handleToken = useCallback((token) => setCaptchaToken(token), []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (!identifier.trim() || !password) {
      setError('Please enter your Registration ID / Email / Phone No. and Password.');
      return;
    }
    if (!authConfig.turnstileEnabled) {
      setError('Human verification is temporarily unavailable. Please try again later.');
      return;
    }
    if (!captchaToken) {
      setError('Please complete the "I am not a robot" CAPTCHA verification.');
      return;
    }

    setLoading(true);
    try {
      const result = await login(identifier.trim(), password, captchaToken, subdomain);
      if (result.requiresPasswordChange) {
        addToast('First login detected. Please set your permanent password.');
        navigate('/change-password-required', { replace: true });
        return;
      }

      const role = result.user.role;
      addToast(`Welcome back, ${result.user.fullName}`);
      if (role === 'ADMIN') navigate('/admin/dashboard', { replace: true });
      else if (role === 'FACULTY') navigate('/faculty/dashboard', { replace: true });
      else navigate('/student/dashboard', { replace: true });
    } catch (err) {
      const msg = getFriendlyErrorMessage(err, 'Sign in failed. Please verify your credentials.');
      setError(msg);
      addToast(msg, 'error');
      setCaptchaReset((c) => c + 1);
    } finally {
      setLoading(false);
    }
  };

  const fromIntroRoute = Boolean(location.state?.fromIntro);
  const shouldAnimateReveal = embedded ? revealActive : !fromIntroRoute;

  if (isNativeApp && !embedded && !subdomain) {
    return <Navigate to="/institution-setup" replace />;
  }

  return (
    <div className="relative min-h-[100dvh] w-full overflow-x-hidden flex flex-col justify-between bg-[#071636]">
      {/* High-resolution Kishkinda University campus architectural photograph */}
      <div
        aria-hidden="true"
        className="fixed inset-0 bg-cover bg-center bg-no-repeat scale-[1.01]"
        style={{ backgroundImage: `url(${campusImage})` }}
      />
      {/* Subtle deep-blue/slate readability overlay */}
      <div
        aria-hidden="true"
        className="fixed inset-0 bg-gradient-to-b from-[#071636]/55 via-slate-950/42 to-[#06112B]/82"
      />

      {/* Top Bar: Clean Campus Switcher (no truncated https:// URL) */}
      <div className="relative z-10 w-full max-w-6xl mx-auto px-4 sm:px-8 pt-[calc(1rem+env(safe-area-inset-top))] sm:pt-5 flex items-center justify-between gap-2.5">
        <div className="inline-flex items-center gap-2 rounded-full bg-slate-950/60 backdrop-blur-md border border-white/15 px-3.5 py-1.5 text-xs text-white/95">
          <Globe className="h-3.5 w-3.5 text-[#FACC15] shrink-0" />
          <span
            title={institutionUrl || undefined}
            className="font-medium whitespace-nowrap"
          >
            {institutionInfo.displayName || 'Select Campus'}
          </span>
          <span className="text-white/30">·</span>
          <Link
            to="/institution-setup"
            className="font-semibold text-[#FACC15] hover:underline shrink-0"
          >
            {subdomain ? 'Switch' : 'Set Campus'}
          </Link>
        </div>

        {!isNativeApp && (
          <Link
            to="/features"
            className="rounded-full bg-slate-950/60 backdrop-blur-md border border-white/15 px-3.5 py-1.5 text-xs font-medium text-white/90 hover:text-white hover:bg-slate-950/80 transition-colors shrink-0 whitespace-nowrap"
          >
            <span className="hidden sm:inline">Platform Overview</span>
            <span className="sm:hidden">Overview</span>
          </Link>
        )}
      </div>

      {/* Main Centered University Logo + Welcome Heading + Dark Glass Login Card */}
      <main className="relative z-10 flex-1 flex flex-col items-center justify-center px-4 sm:px-6 py-6 sm:py-8">
        <motion.div
          initial={shouldAnimateReveal ? { opacity: 0, y: embedded ? 20 : 12 } : false}
          animate={shouldAnimateReveal ? { opacity: 1, y: 0 } : { opacity: 0, y: 20 }}
          transition={{ duration: 0.48, ease: [0.22, 1, 0.36, 1] }}
          className="w-full max-w-[540px] flex flex-col items-center"
        >
          {/* University Logo + Welcome Heading */}
          <div className="text-center mb-6 sm:mb-7 flex flex-col items-center">
            {institutionInfo.isKishkinda ? (
              <div className="rounded-2xl bg-white/95 p-2.5 shadow-xl border border-white/60 mb-4">
                <img
                  src={kishkindaLogo}
                  alt="Kishkinda University Logo"
                  className="h-16 w-16 sm:h-20 sm:w-20 object-contain"
                />
              </div>
            ) : (
              <div className="h-16 w-16 sm:h-20 sm:w-20 rounded-2xl bg-white/95 text-[#0B235B] shadow-xl border border-white/60 flex items-center justify-center mb-4">
                <Building2 className="h-9 w-9" />
              </div>
            )}

            <p className="font-display text-lg sm:text-2xl font-medium tracking-wider uppercase text-[#FDE047] drop-shadow-[0_2px_8px_rgba(0,0,0,0.65)]">
              WELCOME TO
            </p>
            <h1 className="font-display text-3xl sm:text-4xl lg:text-[2.65rem] font-bold tracking-tight text-[#FACC15] drop-shadow-[0_3px_12px_rgba(0,0,0,0.75)] mt-0.5">
              {institutionInfo.displayName}
            </h1>
          </div>

          {/* Dark Glass Login Card */}
          <div className="w-full rounded-2xl bg-slate-950/72 backdrop-blur-md border border-white/15 shadow-[0_24px_64px_rgba(0,0,0,0.55)] px-4 py-5 sm:p-7 space-y-5">
            <h2 className="font-display text-lg sm:text-xl font-semibold text-white">
              Sign in here
            </h2>

            {error && (
              <div
                role="alert"
                className="rounded-xl border border-red-400/50 bg-red-950/80 px-4 py-3 text-xs sm:text-sm text-red-100 flex items-start gap-2.5"
              >
                <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5 text-red-300" />
                <span>{error}</span>
              </div>
            )}

            <form onSubmit={handleSubmit} className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                <div>
                  <label htmlFor="portal-identifier" className="sr-only">
                    Registration ID, Email, or Phone Number
                  </label>
                  <input
                    id="portal-identifier"
                    type="text"
                    required
                    value={identifier}
                    onChange={(e) => setIdentifier(e.target.value)}
                    placeholder="Registration ID / Email / Phone No."
                    autoComplete="username"
                    className="w-full rounded-xl bg-white border border-slate-200 px-3.5 py-3 text-sm text-slate-900 placeholder:text-slate-400 shadow-sm focus:outline-none focus:ring-2 focus:ring-[#FACC15]"
                  />
                </div>

                <div className="relative">
                  <label htmlFor="portal-password" className="sr-only">
                    Password
                  </label>
                  <input
                    id="portal-password"
                    type={showPw ? 'text' : 'password'}
                    required
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Password"
                    autoComplete="current-password"
                    className="w-full rounded-xl bg-white border border-slate-200 px-3.5 py-3 pr-10 text-sm text-slate-900 placeholder:text-slate-400 shadow-sm focus:outline-none focus:ring-2 focus:ring-[#FACC15]"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPw(!showPw)}
                    aria-label={showPw ? 'Hide password' : 'Show password'}
                    className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-500 hover:text-slate-800"
                  >
                    {showPw ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                </div>
              </div>

              {/* Cloudflare Turnstile "I'm not a robot" Verification */}
              <TurnstileWidget
                siteKey={authConfig.turnstileSiteKey}
                enabled={authConfig.turnstileEnabled}
                loading={configLoading}
                wakeupStatus={wakeupNotice}
                configError={configError}
                diagnostic={configDiagnostic}
                onRetryConfig={loadAuthConfig}
                onTokenChange={handleToken}
                resetSignal={captchaReset}
              />

              <button
                type="submit"
                disabled={loading || !authConfig.turnstileEnabled || !captchaToken}
                className={`w-full rounded-xl py-3 px-5 font-display text-sm sm:text-base font-semibold tracking-wide transition-all flex items-center justify-center gap-2 ${
                  loading || !authConfig.turnstileEnabled || !captchaToken
                    ? 'bg-slate-400/75 text-white/90 cursor-not-allowed'
                    : 'bg-[#1668E8] hover:bg-[#1255C2] text-white shadow-lg shadow-blue-900/40 cursor-pointer'
                }`}
              >
                {loading && (
                  <span className="h-4 w-4 animate-spin rounded-full border-2 border-white border-t-transparent" />
                )}
                <span>{loading ? 'Signing in...' : 'Sign in'}</span>
              </button>
            </form>

            <div className="pt-1 flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs text-white/85">
              <Link to="/forgot-password" className="hover:text-[#FACC15] transition-colors">
                Forgot password?
              </Link>
              <button
                type="button"
                onClick={() => setHelpOpen(true)}
                className="inline-flex items-center gap-1 hover:text-[#FACC15] transition-colors text-left sm:text-right"
              >
                Need assistance? Get Help Here
              </button>
            </div>
          </div>
        </motion.div>
      </main>

      {/* Bottom Footer Bar with Powered by SmartAttend */}
      <footer className="relative z-10 w-full px-5 pb-4 flex items-center justify-end">
        <div className="inline-flex items-center gap-2 rounded-lg bg-slate-950/50 backdrop-blur-sm border border-white/10 px-2.5 py-1 text-xs text-white/90">
          <UploadedLogoIcon mode="badge" className="h-5 w-5 rounded-md" />
          <span className="font-medium tracking-tight">powered by Smartattend</span>
        </div>
      </footer>

      {/* Assistance Modal */}
      {helpOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/70 backdrop-blur-sm">
          <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white text-slate-900 p-6 shadow-2xl space-y-4">
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <div className="h-9 w-9 rounded-xl bg-blue-50 text-blue-700 flex items-center justify-center">
                  <HelpCircle className="h-5 w-5" />
                </div>
                <div>
                  <h3 className="font-display font-bold text-base">Portal Sign-In Assistance</h3>
                  <p className="text-xs text-slate-500">Admin, Faculty & Student Login Support</p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setHelpOpen(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="space-y-2.5 text-xs sm:text-sm text-slate-600 leading-relaxed">
              <p>
                <strong>First-time users:</strong> Student and Faculty accounts are created strictly by the University Administrator. Check your registered university email for your auto-generated ID and 24-hour temporary password.
              </p>
              <p>
                <strong>Expired temporary password?</strong> Temporary passwords expire after 24 hours. Ask your University Administrator to resend fresh temporary credentials.
              </p>
              <p>
                <strong>Role detection:</strong> Sign in with your Admin ID, Faculty ID, Student Registration ID, registered email, or registered mobile number — your role portal loads automatically.
              </p>
            </div>

            <div className="pt-2 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100">
              <Link
                to="/contact"
                className="text-xs font-semibold text-blue-700 hover:underline"
              >
                Contact University IT Support
              </Link>
              <button
                type="button"
                onClick={() => setHelpOpen(false)}
                className="rounded-xl bg-slate-900 text-white px-4 py-2 text-xs font-semibold hover:bg-slate-800"
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
