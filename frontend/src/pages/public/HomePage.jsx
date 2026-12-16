import React, { useCallback, useEffect, useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { Capacitor } from '@capacitor/core';
import { motion } from 'framer-motion';
import {
  QrCode, Sparkles, ShieldCheck, BarChart3, Clock, FileSpreadsheet,
  GraduationCap, Users, CheckCircle2, ArrowRight, Lock, MailCheck, Layers
} from 'lucide-react';
import { PublicLayout } from '../../components/layout/PublicLayout';
import { BrandIntro } from '../../components/public/BrandIntro';
import { InstitutionUrlPage } from './InstitutionUrlPage';
import { SmartAttendLogo } from '../../components/ui/Logo';
import { useAuth } from '../../context/AuthContext';
import { useInstitution } from '../../context/InstitutionContext';
import api, { checkBackendHealth } from '../../api/client';

const INTRO_SESSION_KEY = 'smartattend_intro_seen';

export function HomePage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const { subdomain } = useInstitution();
  const isNativeApp = Capacitor.isNativePlatform();
  const [liveStats, setLiveStats] = useState({ departments: 0, students: 0, faculty: 0 });
  const [showIntro, setShowIntro] = useState(() => {
    try {
      return sessionStorage.getItem(INTRO_SESSION_KEY) !== 'true';
    } catch {
      return false;
    }
  });
  const [revealNextScreen, setRevealNextScreen] = useState(false);

  useEffect(() => {
    // Silently pre-warm the Render backend during splash/startup so institution check is fast
    checkBackendHealth({ timeoutMs: 25000 }).catch(() => {});
  }, []);

  useEffect(() => {
    if (showIntro) {
      try {
        sessionStorage.setItem(INTRO_SESSION_KEY, 'true');
      } catch {
        // Ignore storage restrictions
      }
      return;
    }
    if (!isNativeApp) {
      api.get('/public/stats').then((res) => setLiveStats(res.data)).catch(() => {});
    }
  }, [showIntro, isNativeApp]);

  const startNextScreenTransition = useCallback(() => {
    setRevealNextScreen(true);
  }, []);

  const resolvePostIntroTarget = useCallback(() => {
    if (isNativeApp && user) {
      if (user.mustChangePassword) return { path: '/change-password-required', state: undefined };
      if (user.role === 'ADMIN') return { path: '/admin/dashboard', state: undefined };
      if (user.role === 'FACULTY') return { path: '/faculty/dashboard', state: undefined };
      if (user.role === 'STUDENT') return { path: '/student/dashboard', state: undefined };
    }
    return { path: '/institution-setup', state: { settled: true } };
  }, [isNativeApp, user]);

  const finishIntroTransition = useCallback(() => {
    try {
      sessionStorage.setItem(INTRO_SESSION_KEY, 'true');
    } catch {
      // Ignore storage restrictions
    }
    setShowIntro(false);
    const target = resolvePostIntroTarget();
    navigate(target.path, { replace: true, state: target.state });
  }, [navigate, resolvePostIntroTarget]);

  const skipIntroImmediately = useCallback(() => {
    try {
      sessionStorage.setItem(INTRO_SESSION_KEY, 'true');
    } catch {
      // Ignore storage restrictions
    }
    setRevealNextScreen(true);
    setShowIntro(false);
    const target = resolvePostIntroTarget();
    navigate(target.path, { replace: true, state: target.state });
  }, [navigate, resolvePostIntroTarget]);
  const features = [
    { icon: QrCode, title: 'Dynamic QR Attendance', desc: 'Time-limited encrypted QR sessions with live scan tracking and automatic duplicate-scan protection.' },
    { icon: Sparkles, title: 'Groq AI Analytics', desc: 'Backend-verified attendance data explained in natural language for admins, faculty, and students.' },
    { icon: BarChart3, title: 'Real-Time Dashboards', desc: 'Department comparisons, daily trends, and low-attendance (<75%) early-warning alerts.' },
    { icon: Clock, title: 'Conflict-Free Timetables', desc: 'Automatic detection of faculty, room, and section overlaps across weekly academic schedules.' },
    { icon: FileSpreadsheet, title: 'PDF & Excel Reports', desc: 'One-click daily, monthly, student, faculty, and department exports for academic audits.' },
    { icon: MailCheck, title: 'Admin-Managed Credentials', desc: 'Zero public registration; Admin creates accounts with random 24h temporary passwords and mandatory first-login change.' },
  ];

  const portals = [
    {
      role: 'Admin Portal',
      accent: 'border-t-blue-700',
      badge: 'bg-blue-50 text-blue-700',
      desc: 'Provision departments, semesters, sections, subjects, student & faculty IDs, timetable slots, allocations, and university-wide reports.',
      points: ['Sequential transaction-safe IDs & random passwords', 'Bulk Excel student & faculty import', 'Audit trails & low-attendance email alerts'],
    },
    {
      role: 'Faculty Portal',
      accent: 'border-t-emerald-600',
      badge: 'bg-emerald-50 text-emerald-700',
      desc: 'Access strictly allocated subjects and sections, mark manual or QR attendance, edit records with audit reasons, and review absent lists.',
      points: ['One-click Mark All Present', 'Live QR code generator with countdown', 'Scoped AI teaching & absent summaries'],
    },
    {
      role: 'Student Portal',
      accent: 'border-t-violet-600',
      badge: 'bg-violet-50 text-violet-700',
      desc: 'Track subject-wise percentages, interactive monthly calendar, weekly timetable, 75% shortage recovery count, and personal AI advisor.',
      points: ['Color-coded attendance calendar', 'Exact classes needed to reach 75%', 'QR check-in & personal PDF reports'],
    },
  ];

  if (showIntro) {
    return (
      <div className="relative min-h-[100dvh] overflow-x-hidden bg-white">
        {!(isNativeApp && user) && <InstitutionUrlPage revealActive={revealNextScreen} />}
        <BrandIntro
          onStartExit={startNextScreenTransition}
          onComplete={finishIntroTransition}
          onSkip={skipIntroImmediately}
        />
      </div>
    );
  }

  if (isNativeApp) {
    if (user?.mustChangePassword) return <Navigate to="/change-password-required" replace />;
    if (user?.role === 'ADMIN') return <Navigate to="/admin/dashboard" replace />;
    if (user?.role === 'FACULTY') return <Navigate to="/faculty/dashboard" replace />;
    if (user?.role === 'STUDENT') return <Navigate to="/student/dashboard" replace />;
    if (!subdomain) return <Navigate to="/institution-setup" replace />;
    return <Navigate to="/login" replace />;
  }

  return (
    <PublicLayout>
      {/* Hero Section */}
      <section className="relative overflow-hidden bg-gradient-to-b from-slate-50 via-white to-white dark:from-slate-900 dark:via-slate-950 dark:to-slate-950 pt-14 pb-20">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="max-w-3xl mx-auto text-center">
            <div className="flex justify-center mb-5">
              <div className="inline-flex items-center justify-center rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 shadow-sm px-5 py-3">
                <SmartAttendLogo size="lg" showUniversity={false} showTagline />
              </div>
            </div>
              <motion.div
                initial={{ opacity: 0, y: 12 }}
                animate={{ opacity: 1, y: 0 }}
                className="inline-flex items-center gap-2 rounded-full border border-blue-200 bg-blue-50/80 dark:border-blue-800 dark:bg-blue-950/60 px-3.5 py-1 text-xs font-semibold text-blue-700 dark:text-blue-300 mb-6"
              >
                <GraduationCap className="h-3.5 w-3.5" />
                Kishkinda University, Ballari · Official Academic Platform
              </motion.div>

            <motion.h1
              initial={{ opacity: 0, y: 14 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.05 }}
              className="font-display text-4xl sm:text-5xl lg:text-6xl font-extrabold tracking-tight text-slate-900 dark:text-white leading-[1.1]"
            >
              Smarter Attendance. <span className="text-blue-700 dark:text-blue-400">Better Academic Insights.</span>
            </motion.h1>

            <motion.p
              initial={{ opacity: 0, y: 14 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.1 }}
              className="mt-6 text-base sm:text-lg text-slate-600 dark:text-slate-300 leading-relaxed"
            >
              SMART ATTEND unifies attendance capture, dynamic QR verification, conflict-free timetabling,
              and Groq AI analytics across Admin, Faculty, and Student portals at Kishkinda University, Ballari.
            </motion.p>

            <motion.div
              initial={{ opacity: 0, y: 14 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.15 }}
              className="mt-8 flex flex-wrap items-center justify-center gap-3.5"
            >
              <Link
                to="/login"
                className="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-blue-700 hover:bg-blue-800 text-white text-sm font-semibold shadow-sm transition-all"
              >
                Get Started <ArrowRight className="h-4 w-4" />
              </Link>
              <Link
                to="/features"
                className="inline-flex items-center gap-2 px-6 py-3 rounded-xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 hover:bg-slate-50 dark:hover:bg-slate-800 text-sm font-semibold text-slate-800 dark:text-slate-200 transition-all"
              >
                Explore Features
              </Link>
            </motion.div>
          </div>

          {/* Dashboard Preview */}
          <motion.div
            initial={{ opacity: 0, y: 24 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.25 }}
            className="mt-14 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 shadow-elevated overflow-hidden"
          >
            <div className="px-4 py-3 border-b border-slate-100 dark:border-slate-800 bg-slate-50 dark:bg-slate-950 flex items-center justify-between">
              <div className="flex items-center gap-1.5">
                <span className="h-2.5 w-2.5 rounded-full bg-red-400" />
                <span className="h-2.5 w-2.5 rounded-full bg-amber-400" />
                <span className="h-2.5 w-2.5 rounded-full bg-emerald-400" />
              </div>
              <span className="text-[11px] font-semibold text-slate-500">SMART ATTEND · University Command Center</span>
              <span className="text-[11px] font-semibold text-emerald-600">● Live</span>
            </div>
            <div className="p-6 grid grid-cols-2 lg:grid-cols-4 gap-4 bg-slate-50/50 dark:bg-slate-900">
              {[
                { label: 'Enrolled Students', val: liveStats.students, tone: 'text-blue-700' },
                { label: 'Active Departments', val: liveStats.departments, tone: 'text-slate-900 dark:text-white' },
                { label: 'Faculty Members', val: liveStats.faculty, tone: 'text-emerald-600' },
                { label: 'Threshold Monitoring', val: '75% Min', tone: 'text-amber-600' },
              ].map((m, i) => (
                <div key={i} className="rounded-xl border border-slate-200/80 dark:border-slate-800 bg-white dark:bg-slate-950 p-4">
                  <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">{m.label}</p>
                  <p className={`mt-1.5 font-display text-2xl font-bold ${m.tone}`}>{m.val}</p>
                </div>
              ))}
            </div>
          </motion.div>
        </div>
      </section>

      {/* Feature Cards */}
      <section className="py-20 border-t border-slate-100 dark:border-slate-900">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="text-center max-w-2xl mx-auto mb-12">
            <h2 className="font-display text-3xl font-bold tracking-tight">Enterprise Academic Capabilities</h2>
            <p className="mt-3 text-sm text-slate-600 dark:text-slate-400">
              Engineered for precision, security, and clarity across every academic department.
            </p>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {features.map((f, i) => (
              <div key={i} className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-6 shadow-card hover:shadow-elevated transition-all">
                <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/60 text-blue-700 dark:text-blue-300 flex items-center justify-center mb-4">
                  <f.icon className="h-5 w-5" />
                </div>
                <h3 className="font-display text-base font-bold mb-2">{f.title}</h3>
                <p className="text-sm text-slate-600 dark:text-slate-400 leading-relaxed">{f.desc}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Three Portals */}
      <section className="py-20 bg-slate-50 dark:bg-slate-900/50 border-y border-slate-200/70 dark:border-slate-800">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="text-center max-w-2xl mx-auto mb-12">
            <h2 className="font-display text-3xl font-bold tracking-tight">Three Dedicated Role Portals</h2>
            <p className="mt-3 text-sm text-slate-600 dark:text-slate-400">
              Strict backend authorization ensures every user sees only what they are authorized to manage or view.
            </p>
          </div>
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {portals.map((p, i) => (
              <div key={i} className={`rounded-2xl border border-slate-200 dark:border-slate-800 border-t-4 ${p.accent} bg-white dark:bg-slate-900 p-6 shadow-card`}>
                <span className={`inline-block px-3 py-1 rounded-full text-xs font-bold ${p.badge} mb-4`}>{p.role}</span>
                <p className="text-sm text-slate-600 dark:text-slate-300 leading-relaxed mb-5">{p.desc}</p>
                <ul className="space-y-2.5">
                  {p.points.map((pt, j) => (
                    <li key={j} className="flex items-start gap-2 text-xs font-medium text-slate-700 dark:text-slate-300">
                      <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0 mt-0.5" />
                      <span>{pt}</span>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* How It Works + AI + Security */}
      <section className="py-20">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 space-y-16">
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-10 items-center">
            <div className="space-y-4">
              <span className="inline-flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-blue-700 dark:text-blue-400">
                <Layers className="h-4 w-4" /> Workflow
              </span>
              <h2 className="font-display text-3xl font-bold tracking-tight">From Onboarding to Insights in 4 Steps</h2>
              <div className="space-y-4 pt-2">
                {[
                  ['1. Admin Provisions Campus Structure', 'Departments, semesters, sections, subjects, and student/faculty IDs are generated securely.'],
                  ['2. Credential Email & Mandatory First Login', 'New users receive a 24h random temporary password via SMTP and set their own password on first login.'],
                  ['3. Manual or Live QR Attendance', 'Faculty mark allocated classes manually or project expiring QR codes with duplicate-scan prevention.'],
                  ['4. AI Insights & Compliance Reports', 'Groq AI explains verified attendance metrics while admins export audit-ready PDF & Excel reports.'],
                ].map(([title, body], idx) => (
                  <div key={idx} className="rounded-xl border border-slate-200 dark:border-slate-800 p-4 bg-white dark:bg-slate-900">
                    <h4 className="text-sm font-bold">{title}</h4>
                    <p className="text-xs text-slate-500 dark:text-slate-400 mt-1">{body}</p>
                  </div>
                ))}
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-slate-950 text-white p-8 space-y-6">
              <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-blue-500/20 text-blue-300 text-xs font-semibold">
                <Sparkles className="h-3.5 w-3.5" /> Groq AI · Backend-Verified Intelligence
              </div>
              <h3 className="font-display text-2xl font-bold">Zero Hallucinated Attendance Figures</h3>
              <p className="text-sm text-slate-300 leading-relaxed">
                Every AI query is grounded in official calculations computed by our Java Spring Boot engine.
                Groq API keys remain strictly server-side, and each user can only query their authorized scope.
              </p>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-2">
                <div className="rounded-xl bg-white/5 border border-white/10 p-4">
                  <ShieldCheck className="h-5 w-5 text-emerald-400 mb-2" />
                  <p className="text-xs font-bold">JWT + RBAC Security</p>
                  <p className="text-[11px] text-slate-400 mt-1">Spring Security enforces role & class ownership on every endpoint.</p>
                </div>
                <div className="rounded-xl bg-white/5 border border-white/10 p-4">
                  <Lock className="h-5 w-5 text-blue-400 mb-2" />
                  <p className="text-xs font-bold">Full Audit Trail</p>
                  <p className="text-[11px] text-slate-400 mt-1">Every attendance edit logs old status, new status, user, and reason.</p>
                </div>
              </div>
              <Link
                to="/login"
                className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold"
              >
                Launch SMART ATTEND <ArrowRight className="h-4 w-4" />
              </Link>
            </div>
          </div>
        </div>
      </section>
    </PublicLayout>
  );
}
