import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { motion } from 'framer-motion';
import { CheckCircle2, Eye, EyeOff, KeyRound, LogOut, ShieldAlert } from 'lucide-react';
import { Card, Button } from '../../components/ui/UI';
import { SmartAttendLogo } from '../../components/ui/Logo';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';

export function MandatoryPasswordChangePage() {
  const { user, completeFirstLoginPasswordChange, logout } = useAuth();
  const { addToast } = useToast();
  const navigate = useNavigate();

  const [temporaryPassword, setTemporaryPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showTemp, setShowTemp] = useState(false);
  const [showNew, setShowNew] = useState(false);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const rules = useMemo(
    () => [
      { label: 'At least 8 characters', ok: newPassword.length >= 8 },
      { label: 'Uppercase letter (A-Z)', ok: /[A-Z]/.test(newPassword) },
      { label: 'Lowercase letter (a-z)', ok: /[a-z]/.test(newPassword) },
      { label: 'Number (0-9)', ok: /[0-9]/.test(newPassword) },
      { label: 'Special character (@, #, $, !, etc.)', ok: /[^A-Za-z0-9]/.test(newPassword) },
      { label: 'Passwords match', ok: Boolean(newPassword) && newPassword === confirmPassword },
    ],
    [newPassword, confirmPassword]
  );

  const allRulesValid = rules.every((r) => r.ok) && temporaryPassword.length > 0;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!allRulesValid) {
      setError('Please complete your temporary password and satisfy all new password requirements.');
      return;
    }

    setSubmitting(true);
    try {
      const updatedUser = await completeFirstLoginPasswordChange(temporaryPassword, newPassword, confirmPassword);
      addToast('Password updated! Redirecting to your portal.');
      if (updatedUser.role === 'ADMIN') navigate('/admin/dashboard', { replace: true });
      else if (updatedUser.role === 'FACULTY') navigate('/faculty/dashboard', { replace: true });
      else navigate('/student/dashboard', { replace: true });
    } catch (err) {
      const msg = err.response?.data?.message || 'Unable to update password. Check your temporary password.';
      setError(msg);
      addToast(msg, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleSignOut = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="min-h-screen bg-slate-50 dark:bg-slate-950 flex flex-col items-center justify-center px-4 py-12">
      <motion.div
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        className="w-full max-w-md space-y-5"
      >
        <div className="flex items-center justify-between">
          <SmartAttendLogo size="sm" showUniversity={false} showTagline />
          <button
            type="button"
            onClick={handleSignOut}
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-slate-800 dark:hover:text-white"
          >
            <LogOut className="h-3.5 w-3.5" /> Sign Out
          </button>
        </div>

        <Card className="p-6 sm:p-7 space-y-5">
          <div className="space-y-1.5">
            <div className="inline-flex items-center gap-1.5 rounded-full bg-amber-50 dark:bg-amber-950/60 border border-amber-200 dark:border-amber-800 px-3 py-1 text-xs font-semibold text-amber-800 dark:text-amber-300">
              <KeyRound className="h-3.5 w-3.5" /> Mandatory First-Login Security Step
            </div>
            <h1 className="font-display text-2xl font-bold text-slate-900 dark:text-white">
              Set Your Permanent Password
            </h1>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Signed in as <strong>{user?.fullName}</strong> ({user?.userCode}). You must change your temporary password before accessing your portal.
            </p>
          </div>

          {error && (
            <div className="rounded-xl border border-red-200 bg-red-50 dark:border-red-800 dark:bg-red-950/50 px-3.5 py-2.5 text-xs text-red-700 dark:text-red-300 flex items-start gap-2">
              <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            <div className="space-y-1.5">
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">
                Temporary / Initial Password
              </label>
              <div className="relative">
                <input
                  type={showTemp ? 'text' : 'password'}
                  required
                  value={temporaryPassword}
                  onChange={(e) => setTemporaryPassword(e.target.value)}
                  placeholder="Enter the temporary password you used to sign in"
                  className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-800 px-3.5 py-2.5 pr-10 text-sm focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
                <button
                  type="button"
                  onClick={() => setShowTemp(!showTemp)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                >
                  {showTemp ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
            </div>

            <div className="space-y-1.5">
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">
                New Password
              </label>
              <div className="relative">
                <input
                  type={showNew ? 'text' : 'password'}
                  required
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="Create a strong password"
                  className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-800 px-3.5 py-2.5 pr-10 text-sm focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
                <button
                  type="button"
                  onClick={() => setShowNew(!showNew)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                >
                  {showNew ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
            </div>

            <div className="space-y-1.5">
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">
                Confirm New Password
              </label>
              <input
                type={showNew ? 'text' : 'password'}
                required
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                placeholder="Re-enter your new password"
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-800 px-3.5 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-600"
              />
            </div>

            <ul className="rounded-xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 p-3 space-y-1.5">
              {rules.map((r) => (
                <li
                  key={r.label}
                  className={`flex items-center gap-2 text-xs ${
                    r.ok ? 'text-emerald-700 dark:text-emerald-400 font-medium' : 'text-slate-500'
                  }`}
                >
                  <CheckCircle2 className={`h-3.5 w-3.5 shrink-0 ${r.ok ? 'text-emerald-600' : 'text-slate-300'}`} />
                  <span>{r.label}</span>
                </li>
              ))}
            </ul>

            <Button type="submit" theme="admin" loading={submitting} disabled={!allRulesValid} className="w-full py-2.5">
              Update Password & Continue
            </Button>
          </form>
        </Card>
      </motion.div>
    </div>
  );
}
