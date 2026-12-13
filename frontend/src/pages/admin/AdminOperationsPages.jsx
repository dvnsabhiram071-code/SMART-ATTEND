import React, { useEffect, useState } from 'react';
import { AlertTriangle, Mail, Download, ShieldAlert, Settings as SettingsIcon } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, Badge, PageHeader, Input, Select } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { SettingsView } from '../../components/shared/SettingsView';
import { useToast } from '../../context/ToastContext';

export function LowAttendancePage() {
  const [students, setStudents] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [threshold, setThreshold] = useState(75);
  const [departmentId, setDepartmentId] = useState('');
  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);
  const { addToast } = useToast();

  const load = async () => {
    setLoading(true);
    try {
      const [lowRes, deptRes] = await Promise.all([
        api.get(`/admin/low-attendance?threshold=${threshold}${departmentId ? `&departmentId=${departmentId}` : ''}`),
        api.get('/departments'),
      ]);
      setStudents(lowRes.data);
      setDepartments(deptRes.data);
    } catch {
      addToast('Failed to load low attendance list', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, [threshold, departmentId]);

  const sendAlerts = async () => {
    setSending(true);
    try {
      const res = await api.post(`/admin/low-attendance/notify?threshold=${threshold}`);
      addToast(`Dispatched email & in-app alerts to ${res.data.alertsSent} students`);
    } catch {
      addToast('Failed to send alerts', 'error');
    } finally {
      setSending(false);
    }
  };

  const columns = [
    { header: 'Student ID', accessor: 'studentId', sortKey: 'studentId', render: (r) => <span className="font-mono font-bold text-blue-700">{r.studentId}</span> },
    { header: 'Name', accessor: 'fullName', sortKey: 'fullName' },
    { header: 'Email', accessor: 'email' },
    { header: 'Class', render: (r) => `${r.departmentCode} S${r.semesterNumber}-${r.sectionName}` },
    { header: 'Attended', render: (r) => `${r.presentCount} / ${r.totalClasses}` },
    { header: 'Percentage', accessor: 'percentage', sortKey: 'percentage', render: (r) => <Badge variant="red">{r.percentage}%</Badge> },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Low Attendance Monitoring"
        subtitle="Identify students below university threshold and dispatch automated email + in-app warnings"
        actions={
          <Button theme="admin" onClick={sendAlerts} loading={sending}>
            <Mail className="h-4 w-4" /> Send Warning Alerts ({students.length})
          </Button>
        }
      />

      <Card className="p-4 grid grid-cols-1 sm:grid-cols-2 gap-4 max-w-xl">
        <Input
          label="Threshold (%)"
          type="number"
          min={50}
          max={95}
          value={threshold}
          onChange={(e) => setThreshold(Number(e.target.value) || 75)}
        />
        <Select label="Department" value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}>
          <option value="">All Departments</option>
          {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
        </Select>
      </Card>

      <DataTable columns={columns} data={students} loading={loading} emptyTitle="No students below threshold" emptyDescription="All students currently meet the attendance requirement." />
    </div>
  );
}

export function AuditLogsPage() {
  const [tab, setTab] = useState('login');
  const [logins, setLogins] = useState([]);
  const [audits, setAudits] = useState([]);
  const [accountAudits, setAccountAudits] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([
      api.get('/admin/login-history'),
      api.get('/admin/audit-logs'),
      api.get('/admin/account-audits'),
    ])
      .then(([l, a, acc]) => {
        setLogins(l.data);
        setAudits(a.data);
        setAccountAudits(acc.data);
      })
      .finally(() => setLoading(false));
  }, []);

  const loginCols = [
    { header: 'Timestamp', render: (r) => new Date(r.loginAt).toLocaleString() },
    { header: 'Identifier', accessor: 'identifierUsed' },
    { header: 'User Code', accessor: 'userCode' },
    { header: 'Role', accessor: 'role' },
    { header: 'IP Address', accessor: 'ipAddress' },
    { header: 'Outcome', render: (r) => <Badge variant={r.success ? 'emerald' : 'red'}>{r.success ? 'Success' : r.failureReason || 'Failed'}</Badge> },
  ];

  const auditCols = [
    { header: 'Timestamp', render: (r) => new Date(r.changedAt).toLocaleString() },
    { header: 'Student', render: (r) => `${r.studentId} (${r.studentName})` },
    { header: 'Subject', accessor: 'subjectName' },
    { header: 'Change', render: (r) => `${r.oldStatus || 'NEW'} -> ${r.newStatus}` },
    { header: 'Actor', render: (r) => `${r.changedByName} (${r.changedByCode})` },
    { header: 'Reason', accessor: 'reason' },
  ];

  const accountAuditCols = [
    { header: 'Timestamp', render: (r) => new Date(r.createdAt).toLocaleString() },
    { header: 'Target ID', accessor: 'targetUserCode' },
    { header: 'Email', accessor: 'targetEmail' },
    { header: 'Role', accessor: 'targetRole' },
    { header: 'Action', render: (r) => <Badge variant="blue">{r.action}</Badge> },
    { header: 'Actor', accessor: 'actorUserCode' },
    { header: 'Email Status', render: (r) => <Badge variant={r.emailDeliveryStatus === 'SENT' ? 'emerald' : r.emailDeliveryStatus === 'FAILED' ? 'red' : 'neutral'}>{r.emailDeliveryStatus || 'N/A'}</Badge> },
    { header: 'Details', accessor: 'details' },
  ];

  return (
    <div className="space-y-6">
      <PageHeader title="Security & Audit Logs" subtitle="Track authentication history, account credential events, and attendance modifications" />
      <div className="flex flex-wrap gap-2">
        <button onClick={() => setTab('login')} className={`px-4 py-2 rounded-xl text-xs font-semibold ${tab === 'login' ? 'bg-blue-700 text-white' : 'bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800'}`}>
          Login & Security History
        </button>
        <button onClick={() => setTab('accounts')} className={`px-4 py-2 rounded-xl text-xs font-semibold ${tab === 'accounts' ? 'bg-blue-700 text-white' : 'bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800'}`}>
          Account & Credential Audit
        </button>
        <button onClick={() => setTab('attendance')} className={`px-4 py-2 rounded-xl text-xs font-semibold ${tab === 'attendance' ? 'bg-blue-700 text-white' : 'bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800'}`}>
          Attendance Audit Trail
        </button>
      </div>
      {tab === 'login' ? (
        <DataTable columns={loginCols} data={logins} loading={loading} />
      ) : tab === 'accounts' ? (
        <DataTable columns={accountAuditCols} data={accountAudits} loading={loading} />
      ) : (
        <DataTable columns={auditCols} data={audits} loading={loading} />
      )}
    </div>
  );
}

export function AdminSettingsPage() {
  const [settings, setSettings] = useState({});
  const [saving, setSaving] = useState(false);
  const [testEmailRecipient, setTestEmailRecipient] = useState('');
  const [testingEmail, setTestingEmail] = useState(false);
  const [testEmailResult, setTestEmailResult] = useState(null);
  const { addToast } = useToast();

  useEffect(() => {
    api.get('/admin/settings').then((res) => {
      const map = {};
      res.data.forEach((s) => { map[s.key] = s.value; });
      setSettings(map);
    });
  }, []);

  const saveConfig = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      await api.put('/admin/settings', { settings });
      addToast('University system settings saved');
    } catch {
      addToast('Failed to save settings', 'error');
    } finally {
      setSaving(false);
    }
  };

  const downloadBackup = async () => {
    const res = await api.get('/admin/backup');
    const blob = new Blob([JSON.stringify(res.data, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `smartattend-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
    URL.revokeObjectURL(url);
    addToast('System backup snapshot downloaded');
  };

  const handleSendTestEmail = async (e) => {
    e.preventDefault();
    if (!testEmailRecipient.trim()) return;
    setTestingEmail(true);
    setTestEmailResult(null);
    try {
      const res = await api.post('/admin/test-email', { recipientEmail: testEmailRecipient.trim() });
      setTestEmailResult(res.data);
      addToast(res.data.message);
    } catch (err) {
      const data = err.response?.data;
      const errMsg = data?.errorMessage || data?.message || 'SMTP test email delivery failed';
      setTestEmailResult({
        delivered: false,
        recipientEmail: testEmailRecipient.trim(),
        subject: 'SMART ATTEND Email Configuration Test',
        message: errMsg,
      });
      addToast(errMsg, 'error');
    } finally {
      setTestingEmail(false);
    }
  };

  return (
    <div className="space-y-8">
      <Card className="p-6 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <SettingsIcon className="h-5 w-5 text-blue-600" />
            <div>
              <h3 className="font-display font-bold text-base">University System Configuration</h3>
              <p className="text-xs text-slate-500">Global institutional settings and attendance threshold</p>
            </div>
          </div>
          <Button variant="secondary" size="sm" onClick={downloadBackup}>
            <Download className="h-4 w-4" /> Export Backup Snapshot
          </Button>
        </div>

        <form onSubmit={saveConfig} className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <Input
            label="Institution Name"
            value={settings.INSTITUTION_NAME || ''}
            onChange={(e) => setSettings({ ...settings, INSTITUTION_NAME: e.target.value })}
          />
          <Input
            label="Minimum Attendance Threshold (%)"
            type="number"
            value={settings.ATTENDANCE_THRESHOLD || '75'}
            onChange={(e) => setSettings({ ...settings, ATTENDANCE_THRESHOLD: e.target.value })}
          />
          <Input
            label="Default QR Expiry (Minutes)"
            type="number"
            value={settings.QR_DEFAULT_EXPIRY_MINUTES || '10'}
            onChange={(e) => setSettings({ ...settings, QR_DEFAULT_EXPIRY_MINUTES: e.target.value })}
          />
          <Input
            label="Email Sender Display Name"
            value={settings.SMTP_SENDER_NAME || ''}
            onChange={(e) => setSettings({ ...settings, SMTP_SENDER_NAME: e.target.value })}
          />
          <div className="sm:col-span-2">
            <Button type="submit" theme="admin" loading={saving}>Save System Configuration</Button>
          </div>
        </form>
      </Card>

      <Card className="p-6 space-y-4">
        <div className="flex items-center gap-2.5">
          <Mail className="h-5 w-5 text-blue-600" />
          <div>
            <h3 className="font-display font-bold text-base">SMTP Email Delivery Test</h3>
            <p className="text-xs text-slate-500">
              Send a live test email using the server SMTP configuration (subject: &ldquo;SMART ATTEND Email Configuration Test&rdquo;)
            </p>
          </div>
        </div>
        <form onSubmit={handleSendTestEmail} className="flex flex-col sm:flex-row items-stretch sm:items-end gap-3 max-w-xl">
          <div className="flex-1">
            <Input
              label="Test Recipient Email"
              type="email"
              required
              placeholder="recipient@domain.com"
              value={testEmailRecipient}
              onChange={(e) => setTestEmailRecipient(e.target.value)}
            />
          </div>
          <Button type="submit" theme="admin" loading={testingEmail}>
            <Mail className="h-4 w-4" /> Send Test Email
          </Button>
        </form>
        {testEmailResult && (
          <div
            className={`rounded-xl border px-4 py-3 text-xs flex items-start gap-2 max-w-xl ${
              testEmailResult.delivered
                ? 'border-emerald-200 bg-emerald-50 text-emerald-800 dark:border-emerald-800 dark:bg-emerald-950/40 dark:text-emerald-200'
                : 'border-red-200 bg-red-50 text-red-800 dark:border-red-800 dark:bg-red-950/40 dark:text-red-200'
            }`}
          >
            <span className="font-semibold">{testEmailResult.delivered ? 'Delivered:' : 'Failed:'}</span>
            <span>{testEmailResult.message}</span>
          </div>
        )}
      </Card>

      <SettingsView roleTheme="admin" />
    </div>
  );
}
