import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  CheckCircle2, XCircle, Calendar, Percent, Sparkles, AlertTriangle, QrCode, ArrowRight, Camera
} from 'lucide-react';
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip } from 'recharts';
import api, { executeWithColdStartRecovery, getFriendlyErrorMessage } from '../../api/client';
import { Card, StatCard, Button, Badge, StatusBadge, PageHeader, Modal, Input, Skeleton, ConnectionErrorState } from '../../components/ui/UI';
import { QrCameraScanner } from '../../components/attendance/QrCameraScanner';
import { useToast } from '../../context/ToastContext';

export function StudentDashboard() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [qrModal, setQrModal] = useState(false);
  const [qrToken, setQrToken] = useState('');
  const [cameraActive, setCameraActive] = useState(false);
  const [scanning, setScanning] = useState(false);
  const abortRef = useRef(null);
  const { addToast } = useToast();
  const navigate = useNavigate();

  const load = useCallback(async () => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setLoadError('');
    try {
      const res = await executeWithColdStartRecovery(
        ({ timeout, signal }) => api.get('/student/dashboard', { timeout, signal }),
        { maxWaitMs: 60000, requestTimeoutMs: 20000, initialBackoffMs: 2500, maxBackoffMs: 12000, signal: controller.signal }
      );
      if (controller.signal.aborted || abortRef.current !== controller) return;
      setData(res.data);
    } catch (err) {
      if (controller.signal.aborted || err?.code === 'ERR_CANCELED' || abortRef.current !== controller) return;
      const msg = getFriendlyErrorMessage(err, 'Failed to load Student dashboard.');
      setLoadError(msg);
      addToast(msg, 'error');
    } finally {
      if (abortRef.current === controller && !controller.signal.aborted) {
        setLoading(false);
      }
    }
  }, [addToast]);

  useEffect(() => {
    load();
    return () => abortRef.current?.abort();
  }, [load]);

  const submitQrToken = async (tokenValue) => {
    const cleanToken = (tokenValue || '').trim();
    if (!cleanToken) return;
    setScanning(true);
    try {
      const res = await api.post('/qr/scan', { token: cleanToken });
      addToast(res.data.message);
      setCameraActive(false);
      setQrModal(false);
      setQrToken('');
      load();
    } catch (err) {
      addToast(err.response?.data?.message || 'QR check-in failed', 'error');
    } finally {
      setScanning(false);
    }
  };

  const handleQrScan = async (e) => {
    e.preventDefault();
    await submitQrToken(qrToken);
  };

  if (loading && !data) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-12 w-72" />
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {[...Array(4)].map((_, i) => <Skeleton key={i} className="h-28" />)}
        </div>
      </div>
    );
  }

  if (!data) {
    return (
      <ConnectionErrorState
        title="Unable to load Student Dashboard"
        message={loadError || 'The SMART-ATTEND server could not be reached. Please try again.'}
        onRetry={load}
        theme="student"
      />
    );
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={`Welcome, ${data.fullName}`}
        subtitle={`${data.studentId} · ${data.departmentName} · Semester ${data.semesterNumber} · Section ${data.sectionName}`}
        actions={
          <>
            <Button theme="student" onClick={() => setQrModal(true)}>
              <QrCode className="h-4 w-4" /> QR Check-In
            </Button>
            <Button variant="secondary" onClick={() => navigate('/student/ai-assistant')}>
              <Sparkles className="h-4 w-4 text-violet-600" /> Ask AI Assistant
            </Button>
          </>
        }
      />

      {data.belowThreshold && (
        <Card className="p-4 border-red-300 bg-red-50/80 dark:bg-red-950/40 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-start gap-3">
            <AlertTriangle className="h-5 w-5 text-red-600 shrink-0 mt-0.5" />
            <div>
              <p className="text-sm font-bold text-red-900 dark:text-red-200">
                Low Attendance Warning: {data.overallPercentage}% (Minimum {data.threshold}% required)
              </p>
              <p className="text-xs text-red-700 dark:text-red-300">
                You need to attend <strong>{data.classesNeededFor75}</strong> consecutive classes to reach {data.threshold}%.
              </p>
            </div>
          </div>
          <Button size="sm" variant="danger" onClick={() => navigate('/student/alerts')}>View Details</Button>
        </Card>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          title="Overall Attendance"
          value={`${data.overallPercentage}%`}
          icon={Percent}
          accent={data.belowThreshold ? 'red' : 'violet'}
          subtitle={data.belowThreshold ? 'Below 75% requirement' : 'Eligible (>= 75%)'}
        />
        <StatCard title="Present Classes" value={data.presentClasses} icon={CheckCircle2} accent="emerald" />
        <StatCard title="Absent Classes" value={data.absentClasses} icon={XCircle} accent="red" />
        <StatCard title="Conducted Classes" value={data.totalClasses} icon={Calendar} accent="violet" />
      </div>

      {/* Subject-wise Cards with Progress Bars */}
      <Card className="p-5 space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="font-display font-bold text-sm">Subject-wise Attendance</h3>
          <button onClick={() => navigate('/student/subjects')} className="text-xs font-semibold text-violet-600 hover:underline inline-flex items-center gap-1">
            All Subjects <ArrowRight className="h-3.5 w-3.5" />
          </button>
        </div>
        {data.subjectSummaries.length === 0 ? (
          <p className="text-xs text-slate-400 py-4 text-center">
            No attendance records logged yet. Subject attendance will appear here once sessions are marked.
          </p>
        ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {data.subjectSummaries.map((sub) => (
            <div key={sub.subjectId} className="rounded-xl border border-slate-200 dark:border-slate-800 bg-violet-50/30 dark:bg-slate-800/40 p-4 space-y-2.5">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <span className="text-[11px] font-bold text-violet-700 dark:text-violet-300">{sub.subjectCode}</span>
                  <h4 className="text-sm font-bold">{sub.subjectName}</h4>
                </div>
                <Badge variant={sub.belowThreshold ? 'red' : 'emerald'}>{sub.percentage}%</Badge>
              </div>
              <div className="h-2 w-full rounded-full bg-slate-200 dark:bg-slate-700 overflow-hidden">
                <div
                  className={`h-full rounded-full ${sub.belowThreshold ? 'bg-red-500' : 'bg-violet-600'}`}
                  style={{ width: `${Math.min(100, sub.percentage)}%` }}
                />
              </div>
              <p className="text-xs text-slate-500">
                {sub.present} present · {sub.absent} absent · {sub.total} total
              </p>
            </div>
          ))}
        </div>
        )}
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card className="p-5">
          <h3 className="font-display font-bold text-sm mb-4">Monthly Attendance Summary (%)</h3>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={data.monthlyTrend}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" />
                <XAxis dataKey="month" tick={{ fontSize: 11 }} />
                <YAxis domain={[0, 100]} tick={{ fontSize: 11 }} />
                <Tooltip />
                <Bar dataKey="percentage" name="Attendance %" fill="#7C3AED" radius={[8, 8, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card className="p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="font-display font-bold text-sm">Today's Timetable</h3>
            <button onClick={() => navigate('/student/timetable')} className="text-xs font-semibold text-violet-600 hover:underline">
              Weekly View
            </button>
          </div>
          {data.todayTimetable.length === 0 ? (
            <p className="text-xs text-slate-400 py-6 text-center">No scheduled classes today.</p>
          ) : (
            <div className="space-y-2.5">
              {data.todayTimetable.map((t) => (
                <div key={t.id} className="rounded-xl border border-slate-200 dark:border-slate-800 p-3 flex items-center justify-between">
                  <div>
                    <p className="text-sm font-bold">{t.subjectName}</p>
                    <p className="text-xs text-slate-500">{t.facultyName} · Room {t.classroom}</p>
                  </div>
                  <Badge variant="violet">{String(t.startTime).slice(0, 5)} – {String(t.endTime).slice(0, 5)}</Badge>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>

      {/* Recent Attendance History */}
      <Card className="p-5 space-y-3">
        <div className="flex items-center justify-between">
          <h3 className="font-display font-bold text-sm">Recent Attendance Records</h3>
          <button onClick={() => navigate('/student/history')} className="text-xs font-semibold text-violet-600 hover:underline">
            Full History
          </button>
        </div>
        <div className="divide-y divide-slate-100 dark:divide-slate-800">
          {data.recentAttendance.map((r) => (
            <div key={r.id} className="py-2.5 flex items-center justify-between text-xs">
              <div>
                <p className="font-bold">{r.subjectName} ({r.subjectCode})</p>
                <p className="text-slate-500">{r.sessionDate} · {r.facultyName}</p>
              </div>
              <StatusBadge status={r.status} />
            </div>
          ))}
        </div>
      </Card>

      <Modal
        open={qrModal}
        onClose={() => {
          setCameraActive(false);
          setQrModal(false);
        }}
        title="QR Class Check-In"
        subtitle="Scan the classroom QR code or enter the live token displayed by your faculty"
      >
        <div className="space-y-4">
          <QrCameraScanner
            active={cameraActive}
            onDetected={(detected) => {
              setCameraActive(false);
              setQrToken(detected);
              submitQrToken(detected);
            }}
            onClose={() => setCameraActive(false)}
          />

          <form onSubmit={handleQrScan} className="space-y-4">
            <Input
              label="QR Session Token"
              placeholder="e.g. SA-QR-..."
              required
              value={qrToken}
              onChange={(e) => setQrToken(e.target.value)}
            />
            <div className="flex flex-wrap items-center justify-between gap-2">
              <Button
                type="button"
                variant="secondary"
                onClick={() => setCameraActive((prev) => !prev)}
              >
                <Camera className="h-4 w-4" />
                {cameraActive ? 'Hide Camera' : 'Scan with Camera'}
              </Button>
              <div className="flex items-center gap-2 ml-auto">
                <Button
                  type="button"
                  variant="secondary"
                  onClick={() => {
                    setCameraActive(false);
                    setQrModal(false);
                  }}
                >
                  Cancel
                </Button>
                <Button type="submit" theme="student" loading={scanning}>
                  Mark Present via QR
                </Button>
              </div>
            </div>
          </form>
        </div>
      </Modal>
    </div>
  );
}
