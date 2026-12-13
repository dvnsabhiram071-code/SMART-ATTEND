import React, { useState } from 'react';
import { PublicLayout } from '../../components/layout/PublicLayout';
import { Card, Button, Input } from '../../components/ui/UI';
import { useToast } from '../../context/ToastContext';
import api from '../../api/client';
import { ShieldCheck, QrCode, Sparkles, BarChart3, Users, Calendar, Mail, MapPin, Phone, CheckCircle2 } from 'lucide-react';

export function AboutPage() {
  return (
    <PublicLayout>
      <div className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-16 space-y-10">
        <div className="space-y-4">
          <p className="text-xs font-bold uppercase tracking-wider text-blue-700">About SMART ATTEND</p>
          <h1 className="font-display text-4xl font-extrabold tracking-tight">Built for Kishkinda University, Ballari</h1>
          <p className="text-base text-slate-600 dark:text-slate-300 leading-relaxed">
            SMART ATTEND is an institutional-grade Smart Attendance Management System designed to replace manual registers
            and fragmented spreadsheets with a unified, audit-ready digital campus platform for Kishkinda University, Ballari.
          </p>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {[
            ['Academic Integrity', 'Eliminates proxy attendance using expiring QR tokens, section verification, and immutable audit logs.'],
            ['Real-Time Visibility', 'Empowers Deans, HODs, and Faculty with instant attendance metrics and 75% shortage tracking.'],
            ['Student Empowerment', 'Gives every student transparent subject-wise records, calendars, and catch-up guidance.'],
          ].map(([t, d], i) => (
            <Card key={i} className="p-6 space-y-2">
              <h3 className="font-display font-bold text-lg">{t}</h3>
              <p className="text-sm text-slate-600 dark:text-slate-400 leading-relaxed">{d}</p>
            </Card>
          ))}
        </div>
      </div>
    </PublicLayout>
  );
}

export function FeaturesPage() {
  const list = [
    { icon: Users, title: 'Automated ID Generation', desc: 'Backend transaction-safe IDs like KUB25CSE052 for students and KUB001 for faculty.' },
    { icon: QrCode, title: 'Dynamic QR Attendance', desc: 'Expiring QR codes generated per session with duplicate scan prevention and live counter.' },
    { icon: Sparkles, title: 'Groq AI Analytics', desc: 'Role-scoped AI assistant powered by Groq on the Java backend with verified DB numbers.' },
    { icon: Calendar, title: 'Timetable Conflict Detection', desc: 'Prevents faculty, classroom, and section double-booking automatically.' },
    { icon: BarChart3, title: 'PDF & Excel Reports', desc: 'Download daily, weekly, monthly, student, faculty, subject, and low-attendance reports.' },
    { icon: ShieldCheck, title: 'Spring Security + JWT', desc: 'BCrypt hashing, OTP email activation, RBAC enforcement, and login history tracking.' },
  ];

  return (
    <PublicLayout>
      <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 py-16 space-y-10">
        <div className="max-w-2xl">
          <p className="text-xs font-bold uppercase tracking-wider text-blue-700">Platform Features</p>
          <h1 className="font-display text-4xl font-extrabold tracking-tight mt-2">Everything a Modern University Needs</h1>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {list.map((f, i) => (
            <Card key={i} hover className="p-6 space-y-3">
              <div className="h-10 w-10 rounded-xl bg-blue-50 dark:bg-blue-950/60 text-blue-700 dark:text-blue-300 flex items-center justify-center">
                <f.icon className="h-5 w-5" />
              </div>
              <h3 className="font-display font-bold text-base">{f.title}</h3>
              <p className="text-sm text-slate-600 dark:text-slate-400">{f.desc}</p>
            </Card>
          ))}
        </div>
      </div>
    </PublicLayout>
  );
}

export function HowItWorksPage() {
  const steps = [
    ['Step 1 · University Setup', 'Admin creates departments, semesters (1–8), sections (A, B, C), subjects, and academic years.'],
    ['Step 2 · Account Provisioning', 'Admin registers students and faculty (manually or via Excel). Backend assigns unique IDs and sends activation OTPs.'],
    ['Step 3 · OTP Verification & Activation', 'Faculty and students verify their email OTP and create their personal password.'],
    ['Step 4 · Allocations & Timetables', 'Admin allocates faculty to subjects & sections and builds conflict-free weekly timetables.'],
    ['Step 5 · Attendance Capture', 'Faculty record attendance manually or via live expiring QR codes.'],
    ['Step 6 · Insights & Alerts', 'Students track 75% compliance, admins review low-attendance alerts, and Groq AI explains trends.'],
  ];
  return (
    <PublicLayout>
      <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-16 space-y-8">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-blue-700">Process</p>
          <h1 className="font-display text-4xl font-extrabold tracking-tight mt-2">How SMART ATTEND Works</h1>
        </div>
        <div className="space-y-4">
          {steps.map(([title, desc], i) => (
            <Card key={i} className="p-5 flex items-start gap-4">
              <CheckCircle2 className="h-5 w-5 text-emerald-600 shrink-0 mt-0.5" />
              <div>
                <h3 className="font-display font-bold text-base">{title}</h3>
                <p className="text-sm text-slate-600 dark:text-slate-400 mt-1">{desc}</p>
              </div>
            </Card>
          ))}
        </div>
      </div>
    </PublicLayout>
  );
}

export function ContactPage() {
  const [form, setForm] = useState({ name: '', email: '', subject: '', message: '' });
  const [loading, setLoading] = useState(false);
  const { addToast } = useToast();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const res = await api.post('/public/contact', form);
      addToast(res.data.message);
      setForm({ name: '', email: '', subject: '', message: '' });
    } catch (err) {
      addToast(err.response?.data?.message || 'Unable to send message', 'error');
    } finally {
      setLoading(false);
    }
  };

  return (
    <PublicLayout>
      <div className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-16 grid grid-cols-1 lg:grid-cols-2 gap-10">
        <div className="space-y-6">
          <div>
            <p className="text-xs font-bold uppercase tracking-wider text-blue-700">Contact Us</p>
            <h1 className="font-display text-4xl font-extrabold tracking-tight mt-2">Get in Touch</h1>
            <p className="text-sm text-slate-600 dark:text-slate-400 mt-3">
              Have questions about account activation, attendance corrections, or academic portal access? Reach out to our support desk.
            </p>
          </div>
          <Card className="p-6 space-y-4">
            <div className="flex items-center gap-3 text-sm"><MapPin className="h-4 w-4 text-blue-600" /> Kishkinda University, Ballari, Karnataka</div>
            <div className="flex items-center gap-3 text-sm"><Mail className="h-4 w-4 text-blue-600" /> smartattend@kishkinda.edu.in</div>
            <div className="flex items-center gap-3 text-sm"><Phone className="h-4 w-4 text-blue-600" /> +91 8392 240 100</div>
          </Card>
        </div>
        <Card className="p-6">
          <form onSubmit={handleSubmit} className="space-y-4">
            <Input label="Full Name" required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            <Input label="Email Address" type="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
            <Input label="Subject" required value={form.subject} onChange={(e) => setForm({ ...form, subject: e.target.value })} />
            <div className="space-y-1.5">
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">Message</label>
              <textarea
                required
                rows={4}
                value={form.message}
                onChange={(e) => setForm({ ...form, message: e.target.value })}
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-800 px-3.5 py-2 text-sm"
              />
            </div>
            <Button type="submit" loading={loading} className="w-full">Send Message</Button>
          </form>
        </Card>
      </div>
    </PublicLayout>
  );
}

export function PrivacyPolicyPage() {
  return (
    <PublicLayout>
      <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-16 space-y-6">
        <h1 className="font-display text-3xl font-extrabold">Privacy Policy</h1>
        <p className="text-sm text-slate-600 dark:text-slate-300 leading-relaxed">
          SMART ATTEND at Kishkinda University, Ballari collects and processes academic attendance, enrollment, and authentication metadata solely for academic administration, statutory compliance, and student support.
        </p>
        <Card className="p-6 space-y-3 text-sm text-slate-600 dark:text-slate-300">
          <p><strong>1. Data Security:</strong> All passwords are encrypted with BCrypt. API access is authenticated via signed JWT tokens.</p>
          <p><strong>2. Role Isolation:</strong> Students can access only their own records; faculty can access only classes allocated by the university administration.</p>
          <p><strong>3. AI Processing:</strong> Groq AI analytics receives strictly scoped, pre-computed attendance summaries and never exposes private credentials.</p>
        </Card>
      </div>
    </PublicLayout>
  );
}

export function TermsPage() {
  return (
    <PublicLayout>
      <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-16 space-y-6">
        <h1 className="font-display text-3xl font-extrabold">Terms and Conditions</h1>
        <Card className="p-6 space-y-3 text-sm text-slate-600 dark:text-slate-300">
          <p><strong>1. Authorized Use:</strong> SMART ATTEND portals are exclusively for authorized administrators, faculty, and enrolled students of Kishkinda University, Ballari.</p>
          <p><strong>2. QR Attendance Integrity:</strong> Sharing QR tokens or attempting proxy check-ins violates academic policy and is logged with timestamp and IP audit data.</p>
          <p><strong>3. Minimum Attendance Requirement:</strong> Students must maintain at least 75% attendance unless modified by university academic regulations.</p>
        </Card>
      </div>
    </PublicLayout>
  );
}
