import React, { useState } from 'react';
import { Lock, BellRing, LogOut, ShieldCheck } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, Input, PageHeader } from '../ui/UI';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { useNavigate } from 'react-router-dom';

export function SettingsView({ roleTheme = 'admin' }) {
  const { user, refreshUser, logout } = useAuth();
  const { addToast } = useToast();
  const navigate = useNavigate();

  const [pwForm, setPwForm] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' });
  const [savingPw, setSavingPw] = useState(false);

  const [prefs, setPrefs] = useState({
    notifyEmail: user?.notifyEmail ?? true,
    notifyInApp: user?.notifyInApp ?? true,
  });
  const [savingPrefs, setSavingPrefs] = useState(false);

  const handlePasswordChange = async (e) => {
    e.preventDefault();
    setSavingPw(true);
    try {
      const res = await api.post('/auth/change-password', pwForm);
      addToast(res.data.message || 'Password updated');
      setPwForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
    } catch (err) {
      addToast(err.response?.data?.message || 'Failed to update password', 'error');
    } finally {
      setSavingPw(false);
    }
  };

  const handlePrefsSave = async () => {
    setSavingPrefs(true);
    try {
      await api.put('/auth/preferences', prefs);
      await refreshUser();
      addToast('Notification preferences updated');
    } catch {
      addToast('Failed to save preferences', 'error');
    } finally {
      setSavingPrefs(false);
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader title="Account & Security Settings" subtitle="Manage your password, notifications, and session security" />

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card className="p-6 space-y-4">
          <div className="flex items-center gap-2.5">
            <Lock className="h-5 w-5 text-blue-600" />
            <h3 className="font-display font-bold text-base">Change Password</h3>
          </div>
          <form onSubmit={handlePasswordChange} className="space-y-4">
            <Input
              label="Current Password"
              type="password"
              required
              value={pwForm.currentPassword}
              onChange={(e) => setPwForm({ ...pwForm, currentPassword: e.target.value })}
            />
            <Input
              label="New Password (min 8 characters)"
              type="password"
              required
              minLength={8}
              value={pwForm.newPassword}
              onChange={(e) => setPwForm({ ...pwForm, newPassword: e.target.value })}
            />
            <Input
              label="Confirm New Password"
              type="password"
              required
              value={pwForm.confirmPassword}
              onChange={(e) => setPwForm({ ...pwForm, confirmPassword: e.target.value })}
            />
            <Button type="submit" theme={roleTheme} loading={savingPw}>Update Password</Button>
          </form>
        </Card>

        <div className="space-y-6">
          <Card className="p-6 space-y-4">
            <div className="flex items-center gap-2.5">
              <BellRing className="h-5 w-5 text-emerald-600" />
              <h3 className="font-display font-bold text-base">Notification Preferences</h3>
            </div>
            <label className="flex items-center justify-between p-3 rounded-xl border border-slate-200 dark:border-slate-800 cursor-pointer">
              <div>
                <p className="text-sm font-semibold">Email Notifications</p>
                <p className="text-xs text-slate-500">Receive low attendance warnings & OTP security alerts</p>
              </div>
              <input
                type="checkbox"
                checked={prefs.notifyEmail}
                onChange={(e) => setPrefs({ ...prefs, notifyEmail: e.target.checked })}
                className="h-4 w-4 accent-blue-600"
              />
            </label>
            <label className="flex items-center justify-between p-3 rounded-xl border border-slate-200 dark:border-slate-800 cursor-pointer">
              <div>
                <p className="text-sm font-semibold">In-App Portal Alerts</p>
                <p className="text-xs text-slate-500">Show timetable updates and university notices</p>
              </div>
              <input
                type="checkbox"
                checked={prefs.notifyInApp}
                onChange={(e) => setPrefs({ ...prefs, notifyInApp: e.target.checked })}
                className="h-4 w-4 accent-blue-600"
              />
            </label>
            <Button theme={roleTheme} onClick={handlePrefsSave} loading={savingPrefs}>Save Preferences</Button>
          </Card>

          <Card className="p-6 flex items-center justify-between">
            <div className="flex items-center gap-3">
              <ShieldCheck className="h-5 w-5 text-slate-500" />
              <div>
                <p className="text-sm font-bold">{user?.fullName} ({user?.userCode})</p>
                <p className="text-xs text-slate-500">{user?.email}</p>
              </div>
            </div>
            <Button variant="danger" size="sm" onClick={() => { logout(); navigate('/login'); }}>
              <LogOut className="h-4 w-4" /> Logout
            </Button>
          </Card>
        </div>
      </div>
    </div>
  );
}
