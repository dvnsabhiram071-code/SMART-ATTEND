import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { AlertCircle, ArrowRight, CheckCircle2, Globe, X } from 'lucide-react';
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
  const { subdomain: savedSubdomain, saveInstitution } = useInstitution();
  const [subdomain, setSubdomain] = useState(() => savedSubdomain || '');
  const [touched, setTouched] = useState(false);
  const [submittedEmpty, setSubmittedEmpty] = useState(false);
  const [rejectedInputMsg, setRejectedInputMsg] = useState('');
  const inputRef = useRef(null);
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
    if (revealActive) {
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
    setSubdomain(sanitized);
  };

  const handleClear = () => {
    setSubdomain('');
    setRejectedInputMsg('');
    setSubmittedEmpty(false);
    setTouched(false);
    inputRef.current?.focus();
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    setTouched(true);
    if (!subdomain) {
      setSubmittedEmpty(true);
      inputRef.current?.focus();
      return;
    }
    if (!isValid) return;

    saveInstitution(subdomain);
    try {
      sessionStorage.setItem(ONBOARDING_DONE_KEY, 'true');
    } catch {
      // Ignore storage errors
    }
    navigate('/login');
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
      className="min-h-screen bg-white text-slate-900 flex flex-col"
    >
      {/* Top Desktop Header Bar */}
      <header className="w-full max-w-6xl mx-auto px-5 sm:px-8 lg:px-12 pt-7 sm:pt-10 flex items-center justify-between gap-4">
        <Link
          to="/"
          onClick={handleOverviewNav}
          className="shrink-0 focus:outline-none focus:ring-2 focus:ring-blue-600 rounded-xl"
        >
          <SmartAttendLogo size="lg" showUniversity={false} showTagline />
        </Link>
        <Link
          to="/features"
          onClick={handleOverviewNav}
          className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 px-3.5 py-1.5 text-xs sm:text-sm font-semibold text-slate-600 hover:border-blue-300 hover:text-[#0B235B] transition-colors shrink-0"
        >
          Platform Overview
        </Link>
      </header>

      {/* Main Centered Desktop Workspace Stage */}
      <main className="flex-1 flex flex-col items-center justify-center w-full max-w-6xl mx-auto px-5 sm:px-8 lg:px-12 py-10 sm:py-16">
        <div className="w-full max-w-2xl">
          <form id="institution-url-form" onSubmit={handleSubmit} className="space-y-7">
            <div className="space-y-2.5">
              <p className="text-xs font-bold uppercase tracking-widest text-[#1668E8]">
                Campus Workspace Setup
              </p>
              <h1 className="font-display text-3xl sm:text-4xl font-bold tracking-tight text-[#0B235B]">
                Your Institution URL
              </h1>
              <p className="text-sm sm:text-base text-slate-500">
                Enter your university or institution subdomain to proceed to your portal.
              </p>
            </div>

            {/* Zero-gap inline URL input: https://[your-institute].smartattend.com */}
            <div
              onClick={() => inputRef.current?.focus()}
              className={`group relative cursor-text rounded-2xl border-2 bg-slate-50/70 px-5 sm:px-7 py-5 sm:py-6 transition-all ${
                touched && validationError && !isValid
                  ? 'border-red-300 focus-within:border-red-500 focus-within:ring-4 focus-within:ring-red-500/10'
                  : 'border-slate-200 hover:border-slate-300 focus-within:border-[#1668E8] focus-within:bg-white focus-within:ring-4 focus-within:ring-blue-600/10'
              }`}
            >
              <div className="flex items-center justify-between gap-3">
                <div className="flex items-baseline min-w-0 font-display text-lg sm:text-2xl lg:text-[1.65rem] leading-normal tracking-normal overflow-x-auto no-scrollbar">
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
              {validationError ? (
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

              {submittedEmpty && !subdomain && !rejectedInputMsg && (
                <p className="text-xs sm:text-sm font-medium text-red-600 px-1">
                  Please enter your institution subdomain to continue.
                </p>
              )}
            </div>

            {/* Large NEXT Button */}
            <div className="pt-2 space-y-3">
              <button
                type="submit"
                disabled={!isValid}
                className={`w-full inline-flex items-center justify-center gap-2 rounded-xl py-4 sm:py-[1.1rem] px-6 font-display text-sm sm:text-base font-bold tracking-wider uppercase transition-all focus:outline-none focus:ring-2 focus:ring-[#1668E8] focus:ring-offset-2 ${
                  isValid
                    ? 'bg-[#1668E8] hover:bg-[#1155C4] text-white shadow-lg shadow-blue-600/20 cursor-pointer'
                    : 'bg-slate-200 text-slate-400 cursor-not-allowed'
                }`}
              >
                <span>NEXT</span>
                <ArrowRight className="h-4 w-4 sm:h-5 sm:w-5" />
              </button>
              <p className="text-center text-xs text-slate-400">
                Selected institution URL is saved locally for portal access. Custom domain DNS & backend tenant routing apply when configured.
              </p>
            </div>
          </form>
        </div>
      </main>
    </motion.div>
  );
}
