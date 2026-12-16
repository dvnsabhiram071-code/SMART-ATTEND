import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Capacitor } from '@capacitor/core';
import { motion, useReducedMotion } from 'framer-motion';
import { AlertCircle, ArrowRight, CheckCircle2, Globe, RefreshCw, X } from 'lucide-react';
import api, {
  buildApiErrorDiagnostic,
  checkBackendHealth,
  classifyApiError,
  executeWithColdStartRecovery,
} from '../../api/client';
import { SmartAttendLogo } from '../../components/ui/Logo';
import { useInstitution } from '../../context/InstitutionContext';
import {
  buildInstitutionUrl,
  sanitizeSubdomain,
  validateSubdomain,
} from '../../utils/institutionUrl';

const ONBOARDING_DONE_KEY = 'smartattend_onboarding_done';
const INTRO_SESSION_KEY = 'smartattend_intro_seen';
const EASE_OUT_EXPO = [0.22, 1, 0.36, 1];

export function InstitutionUrlPage({ revealActive = true, instant = false }) {
  const isNativeApp = Capacitor.isNativePlatform();
  const { subdomain: savedSubdomain, saveInstitution } = useInstitution();
  const [subdomain, setSubdomain] = useState(() => savedSubdomain || '');
  const [touched, setTouched] = useState(false);
  const [submittedEmpty, setSubmittedEmpty] = useState(false);
  const [rejectedInputMsg, setRejectedInputMsg] = useState('');
  const [lookupError, setLookupError] = useState('');
  const [lookupDiagnostic, setLookupDiagnostic] = useState(null);
  const [canRetry, setCanRetry] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [statusNotice, setStatusNotice] = useState('');
  const inputRef = useRef(null);
  const submittingRef = useRef(false);
  const abortRef = useRef(null);
  const shouldReduceMotion = useReducedMotion();
  const navigate = useNavigate();
  const location = useLocation();
  const settledFromIntro = Boolean(location.state?.settled);

  useEffect(() => {
    try {
      sessionStorage.setItem(INTRO_SESSION_KEY, 'true');
    } catch {
      // Ignore storage errors
    }
  }, []);

  useEffect(() => {
    return () => {
      abortRef.current?.abort();
    };
  }, []);

  useEffect(() => {
    if (revealActive) {
      checkBackendHealth({ timeoutMs: 25000 }).catch(() => {});
      const timer = setTimeout(() => {
        inputRef.current?.focus();
      }, 150);
      return () => clearTimeout(timer);
    }
  }, [revealActive]);

  const validation = useMemo(() => validateSubdomain(subdomain), [subdomain]);
  const isValid = validation.isValid;
  const validationError = validation.error || rejectedInputMsg;
  const previewUrl = buildInstitutionUrl(subdomain || 'your-institute');

  const handleInputChange = (e) => {
    const { sanitized, hadInvalidChars } = sanitizeSubdomain(e.target.value);

    if (hadInvalidChars) {
      setRejectedInputMsg(
        'Only lowercase letters (a-z), numbers (0-9), and hyphens (-) are allowed. Spaces and symbols were removed.'
      );
    } else {
      setRejectedInputMsg('');
    }

    setTouched(true);
    setSubmittedEmpty(false);
    setLookupError('');
    setLookupDiagnostic(null);
    setCanRetry(false);
    setSubdomain(sanitized);
  };

  const handleClear = () => {
    setSubdomain('');
    setRejectedInputMsg('');
    setSubmittedEmpty(false);
    setLookupError('');
    setLookupDiagnostic(null);
    setCanRetry(false);
    setTouched(false);
    inputRef.current?.focus();
  };

  const verifyAndProceed = async () => {
    setTouched(true);
    setLookupError('');
    setLookupDiagnostic(null);
    setCanRetry(false);
    if (!subdomain) {
      setSubmittedEmpty(true);
      inputRef.current?.focus();
      return;
    }
    if (!isValid || verifying || submittingRef.current) return;

    submittingRef.current = true;
    setVerifying(true);
    setStatusNotice('Connecting to SMART-ATTEND server...');

    const controller = new AbortController();
    abortRef.current = controller;
    const slowTimer = setTimeout(() => {
      if (submittingRef.current) {
        setStatusNotice('Connecting to SMART-ATTEND server... Waiting for server wake-up.');
      }
    }, 3500);

    try {
      const res = await executeWithColdStartRecovery(
        ({ timeout, signal }) =>
          api.get('/public/institution', {
            params: { subdomain },
            timeout,
            signal,
          }),
        {
          maxWaitMs: 240000,
          requestTimeoutMs: 25000,
          healthTimeoutMs: 20000,
          initialBackoffMs: 3000,
          maxBackoffMs: 30000,
          signal: controller.signal,
          onProgress: ({ phase, elapsedMs, nextDelayMs, classified }) => {
            const elapsedSec = Math.max(1, Math.round(elapsedMs / 1000));
            const delaySec = Math.max(1, Math.round(nextDelayMs / 1000));
            if (phase === 'connecting') {
              setStatusNotice('Connecting to SMART-ATTEND server...');
            } else if (phase === 'waiting') {
              const reason = classified?.kind === 'cold_start' ? 'Server is starting up' : 'Server is waking up';
              setStatusNotice(
                `Connecting to SMART-ATTEND server... ${reason} (${elapsedSec}s elapsed, retrying in ${delaySec}s; cold starts can take up to 3–4 min).`
              );
            } else if (phase === 'probing') {
              setStatusNotice(
                `Connecting to SMART-ATTEND server... Checking server health (${elapsedSec}s elapsed).`
              );
            } else if (phase === 'verifying') {
              setStatusNotice('Server ready. Verifying institution URL...');
            }
          },
        }
      );

      const data = res.data || {};
      const isConfigured = Boolean(data.registered ?? data.configured ?? data.isKishkinda);
      if (!isConfigured) {
        setCanRetry(false);
        setLookupError(
          `"${buildInstitutionUrl(subdomain)}" is not a registered SMART ATTEND institution. Check the institution name (for example, kishkindauniversity) or contact your Administrator.`
        );
        return;
      }

      const resolvedSubdomain = (data.subdomain || subdomain).trim().toLowerCase();
      const resolvedUrl = data.portalUrl || buildInstitutionUrl(resolvedSubdomain);
      saveInstitution(resolvedSubdomain, resolvedUrl);
      try {
        sessionStorage.setItem(ONBOARDING_DONE_KEY, 'true');
      } catch {
        // Ignore storage errors
      }
      navigate('/login', { state: { fromInstitutionSetup: true } });
    } catch (err) {
      if (controller.signal.aborted || err?.code === 'ERR_CANCELED') {
        return;
      }
      const classified = classifyApiError(err);
      const diagnostic = classified.diagnostic || buildApiErrorDiagnostic(err);
      setLookupDiagnostic(diagnostic);

      if (classified.kind === 'offline') {
        setCanRetry(true);
        setLookupError(classified.message);
      } else if (classified.kind === 'cors') {
        setCanRetry(false);
        setLookupError(classified.message);
      } else if (classified.kind === 'invalid_request') {
        setCanRetry(false);
        setLookupError(classified.message);
      } else if (classified.kind === 'timeout' || classified.kind === 'cold_start') {
        setCanRetry(true);
        setLookupError(
          'The SMART-ATTEND server did not finish waking up within 4 minutes. Tap Retry to check again.'
        );
      } else if (classified.kind === 'server_error') {
        setCanRetry(true);
        setLookupError(`${classified.message} Tap Retry in a moment.`);
      } else {
        setCanRetry(true);
        setLookupError(classified.message);
      }
    } finally {
      clearTimeout(slowTimer);
      abortRef.current = null;
      submittingRef.current = false;
      setVerifying(false);
      setStatusNotice('');
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    verifyAndProceed();
  };

  const handleOverviewNav = () => {
    try {
      sessionStorage.setItem(ONBOARDING_DONE_KEY, 'true');
    } catch {
      // Ignore storage errors
    }
  };

  const skipMotion = shouldReduceMotion || instant || settledFromIntro;

  return (
    <motion.div
      initial={
        skipMotion
          ? { opacity: 1, y: 0 }
          : { opacity: 0, y: 28 }
      }
      animate={
        revealActive
          ? { opacity: 1, y: 0 }
          : { opacity: 0, y: 28 }
      }
      transition={{ duration: skipMotion ? 0 : 0.62, ease: EASE_OUT_EXPO }}
      className="min-h-[100dvh] bg-white text-slate-900 flex flex-col overflow-x-hidden"
    >
      {/* Top Header Bar */}
      <header className="w-full max-w-6xl mx-auto px-5 sm:px-8 lg:px-12 pt-[calc(1.25rem+env(safe-area-inset-top))] sm:pt-10 flex items-center justify-between gap-4">
        <Link
          to="/"
          onClick={handleOverviewNav}
          className="shrink-0 focus:outline-none focus:ring-2 focus:ring-blue-600 rounded-xl"
        >
          <SmartAttendLogo size="lg" showUniversity={false} showTagline />
        </Link>
        {!isNativeApp && (
          <Link
            to="/features"
            onClick={handleOverviewNav}
            className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 px-3.5 py-1.5 text-xs sm:text-sm font-semibold text-slate-600 hover:border-blue-300 hover:text-[#0B235B] transition-colors shrink-0"
          >
            Platform Overview
          </Link>
        )}
      </header>

      {/* Main Centered Workspace Stage */}
      <main className="flex-1 flex flex-col items-center justify-center w-full max-w-6xl mx-auto px-5 sm:px-8 lg:px-12 py-8 sm:py-16">
        <div className="w-full max-w-2xl">
          <form id="institution-url-form" onSubmit={handleSubmit} className="space-y-6 sm:space-y-7">
            <div className="space-y-2.5">
              <p className="text-xs font-bold uppercase tracking-widest text-[#1668E8]">
                Campus Workspace Setup
              </p>
              <h1 className="font-display text-2xl sm:text-4xl font-bold tracking-tight text-[#0B235B]">
                Your Institution URL
              </h1>
              <p className="text-sm sm:text-base text-slate-500">
                Enter your university or institution name to proceed to your portal.
              </p>
            </div>

            {/* Zero-gap inline URL input: https://[your-institute].smartattend.com */}
            <div
              onClick={() => inputRef.current?.focus()}
              className={`group relative cursor-text rounded-2xl border-2 bg-slate-50/70 px-3.5 sm:px-7 py-4 sm:py-6 transition-all ${
                (touched && validationError && !isValid) || lookupError
                  ? 'border-red-300 focus-within:border-red-500 focus-within:ring-4 focus-within:ring-red-500/10'
                  : 'border-slate-200 hover:border-slate-300 focus-within:border-[#1668E8] focus-within:bg-white focus-within:ring-4 focus-within:ring-blue-600/10'
              }`}
            >
              <div className="flex items-center justify-between gap-2 sm:gap-3">
                <div className="flex items-baseline min-w-0 font-display text-[13px] min-[390px]:text-[14.5px] sm:text-2xl lg:text-[1.65rem] leading-normal tracking-normal overflow-x-auto no-scrollbar">
                  <span
                    aria-hidden="true"
                    className="select-none text-slate-400 font-normal shrink-0"
                  >
                    https://
                  </span>

                  {/* size={1} removes browser default 20-char width so .smartattend.com sits flush beside text */}
                  <div className="relative inline-grid items-center shrink-0">
                    <span
                      aria-hidden="true"
                      className={`col-start-1 row-start-1 invisible whitespace-pre p-0 m-0 ${
                        subdomain ? 'font-semibold' : 'font-normal'
                      }`}
                    >
                      {subdomain || 'your-institute'}
                    </span>
                    <input
                      ref={inputRef}
                      size={1}
                      type="text"
                      aria-label="Institution subdomain"
                      inputMode="url"
                      autoCapitalize="none"
                      autoCorrect="off"
                      spellCheck={false}
                      placeholder="your-institute"
                      value={subdomain}
                      onChange={handleInputChange}
                      onBlur={() => setTouched(true)}
                      className="col-start-1 row-start-1 w-full min-w-0 bg-transparent border-0 p-0 m-0 text-[#0B235B] font-semibold placeholder:text-slate-400 placeholder:font-normal focus:outline-none focus:ring-0"
                    />
                  </div>

                  <span
                    aria-hidden="true"
                    className="select-none text-slate-400 font-normal shrink-0"
                  >
                    .smartattend.com
                  </span>
                </div>

                {subdomain && (
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      handleClear();
                    }}
                    aria-label="Clear subdomain"
                    className="shrink-0 rounded-lg p-1.5 text-slate-400 hover:bg-slate-200/70 hover:text-slate-700 transition-colors"
                  >
                    <X className="h-4 w-4 sm:h-5 sm:w-5" />
                  </button>
                )}
              </div>
            </div>

            {/* Validation feedback or live preview indicator */}
            <div className="min-h-[3.25rem] space-y-2.5">
              {lookupError ? (
                <div
                  role="alert"
                  className="flex flex-col gap-2.5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-xs sm:text-sm font-medium text-red-800"
                >
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2.5">
                    <div className="flex items-start gap-2.5">
                      <AlertCircle className="h-4 w-4 shrink-0 mt-0.5 text-red-600" />
                      <span>{lookupError}</span>
                    </div>
                    {canRetry && (
                      <button
                        type="button"
                        onClick={verifyAndProceed}
                        disabled={!isValid || verifying}
                        className="inline-flex items-center justify-center gap-1.5 rounded-lg bg-red-600 hover:bg-red-700 disabled:opacity-60 px-3 py-1.5 text-xs font-semibold text-white shrink-0 transition-colors cursor-pointer"
                      >
                        <RefreshCw className="h-3.5 w-3.5" />
                        Retry
                      </button>
                    )}
                  </div>
                  {lookupDiagnostic && (
                    <div className="rounded-lg bg-white/80 border border-red-200/80 px-2.5 py-1.5 font-mono text-[11px] text-red-900/80 break-all">
                      Status: {lookupDiagnostic.status ?? 'NO_RESPONSE'} | Code: {lookupDiagnostic.code || 'NONE'} | Origin: {lookupDiagnostic.origin || 'N/A'}
                    </div>
                  )}
                </div>
              ) : verifying && statusNotice ? (
                <div className="flex items-center gap-2.5 rounded-xl border border-blue-100 bg-blue-50/70 px-4 py-3 text-xs sm:text-sm font-medium text-[#0B235B]">
                  <span className="h-4 w-4 animate-spin rounded-full border-2 border-[#1668E8] border-t-transparent shrink-0" />
                  <span>{statusNotice}</span>
                </div>
              ) : validationError ? (
                <div
                  role="alert"
                  className="flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-xs sm:text-sm font-medium text-amber-800"
                >
                  <AlertCircle className="h-4 w-4 shrink-0 mt-0.5 text-amber-600" />
                  <span>{validationError}</span>
                </div>
              ) : isValid ? (
                <div className="flex items-center gap-2.5 rounded-xl border border-blue-100 bg-blue-50/70 px-4 py-3 text-xs sm:text-sm font-medium text-[#0B235B]">
                  <CheckCircle2 className="h-4 w-4 shrink-0 text-[#1668E8]" />
                  <span className="truncate">
                    Portal URL: <strong className="font-semibold">{previewUrl}</strong>
                  </span>
                </div>
              ) : (
                <div className="flex items-center gap-2 text-xs sm:text-sm text-slate-500 px-1">
                  <Globe className="h-4 w-4 shrink-0 text-slate-400" />
                  <span>
                    Use lowercase letters, numbers, or hyphens (for example,{' '}
                    <code className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs text-[#0B235B]">
                      kishkindauniversity
                    </code>
                    ).
                  </span>
                </div>
              )}

              {submittedEmpty && !subdomain && !rejectedInputMsg && !lookupError && (
                <p className="text-xs sm:text-sm font-medium text-red-600 px-1">
                  Please enter your institution subdomain to continue.
                </p>
              )}
            </div>

            {/* Large NEXT Button */}
            <div className="pt-2 pb-[env(safe-area-inset-bottom)] space-y-3">
              <button
                type="submit"
                disabled={!isValid || verifying}
                className={`w-full inline-flex items-center justify-center gap-2 rounded-xl py-4 sm:py-[1.1rem] px-6 font-display text-sm sm:text-base font-bold tracking-wider uppercase transition-all focus:outline-none focus:ring-2 focus:ring-[#1668E8] focus:ring-offset-2 ${
                  isValid && !verifying
                    ? 'bg-[#1668E8] hover:bg-[#1155C4] text-white shadow-lg shadow-blue-600/20 cursor-pointer'
                    : 'bg-slate-200 text-slate-400 cursor-not-allowed'
                }`}
              >
                {verifying && (
                  <span className="h-4 w-4 animate-spin rounded-full border-2 border-white border-t-transparent" />
                )}
                <span>{verifying ? 'Connecting...' : 'NEXT'}</span>
                {!verifying && <ArrowRight className="h-4 w-4 sm:h-5 sm:w-5" />}
              </button>
              <p className="text-center text-xs text-slate-400">
                Your institution URL is verified with SMART ATTEND before opening your university login portal.
              </p>
            </div>
          </form>
        </div>
      </main>
    </motion.div>
  );
}
