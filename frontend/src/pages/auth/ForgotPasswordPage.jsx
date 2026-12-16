import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { KeyRound, Mail } from 'lucide-react';
import { PublicLayout } from '../../components/layout/PublicLayout';
import { Card, Button, Input } from '../../components/ui/UI';
import { useToast } from '../../context/ToastContext';
import api, { getFriendlyErrorMessage } from '../../api/client';

export function ForgotPasswordPage() {
  const [step, setStep] = useState(1);
  const [email, setEmail] = useState('');
  const [otpCode, setOtpCode] = useState('');
  const [devOtpHint, setDevOtpHint] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const { addToast } = useToast();
  const navigate = useNavigate();

  const requestReset = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const res = await api.post('/auth/forgot-password', { email });
      setDevOtpHint(res.data.data?.devOtpPreview || '');
      addToast(res.data.message);
      setStep(2);
    } catch (err) {
      addToast(getFriendlyErrorMessage(err, 'Failed to send reset OTP'), 'error');
    } finally {
      setLoading(false);
    }
  };

  const resetPassword = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const res = await api.post('/auth/reset-password', { email, otpCode, newPassword, confirmPassword });
      addToast(res.data.message);
      navigate('/login');
    } catch (err) {
      addToast(getFriendlyErrorMessage(err, 'Password reset failed'), 'error');
    } finally {
      setLoading(false);
    }
  };

  return (
    <PublicLayout>
      <div className="min-h-[calc(100vh-140px)] flex items-center justify-center px-4 py-12 bg-slate-50 dark:bg-slate-950">
        <Card className="w-full max-w-md p-6 space-y-5">
          <div>
            <h1 className="font-display text-2xl font-bold">Reset Password</h1>
            <p className="text-xs text-slate-500 mt-1">Recover access using your registered institutional email</p>
          </div>

          {step === 1 ? (
            <form onSubmit={requestReset} className="space-y-4">
              <Input label="Registered Email" type="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
              <Button type="submit" loading={loading} className="w-full">
                <Mail className="h-4 w-4" /> Send Reset OTP
              </Button>
            </form>
          ) : (
            <form onSubmit={resetPassword} className="space-y-4">
              {devOtpHint && (
                <div className="rounded-xl bg-blue-50 dark:bg-blue-950/60 border border-blue-200 dark:border-blue-800 p-3 text-xs">
                  SMTP preview OTP: <strong className="font-mono">{devOtpHint}</strong>
                </div>
              )}
              <Input label="OTP Code" required value={otpCode} onChange={(e) => setOtpCode(e.target.value)} />
              <Input label="New Password" type="password" required minLength={8} value={newPassword} onChange={(e) => setNewPassword(e.target.value)} />
              <Input label="Confirm Password" type="password" required value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} />
              <Button type="submit" loading={loading} className="w-full">
                <KeyRound className="h-4 w-4" /> Reset Password
              </Button>
            </form>
          )}

          <div className="text-center text-xs text-slate-500">
            <Link to="/login" className="text-blue-600 font-semibold hover:underline">Back to Sign In</Link>
          </div>
        </Card>
      </div>
    </PublicLayout>
  );
}
