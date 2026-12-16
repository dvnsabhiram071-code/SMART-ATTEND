import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BookOpen, Layers, CalendarCheck, ClipboardCheck, Clock, QrCode, Sparkles, TrendingUp } from 'lucide-react';
import api, { executeWithColdStartRecovery, getFriendlyErrorMessage } from '../../api/client';
import { Card, StatCard, Button, Badge, PageHeader, Skeleton, ConnectionErrorState } from '../../components/ui/UI';
import { useToast } from '../../context/ToastContext';

export function FacultyDashboard() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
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
        ({ timeout, signal }) => api.get('/faculty/dashboard', { timeout, signal }),
        { maxWaitMs: 60000, requestTimeoutMs: 20000, initialBackoffMs: 2500, maxBackoffMs: 12000, signal: controller.signal }
      );
      if (controller.signal.aborted || abortRef.current !== controller) return;
      setData(res.data);
    } catch (err) {
      if (controller.signal.aborted || err?.code === 'ERR_CANCELED' || abortRef.current !== controller) return;
      const msg = getFriendlyErrorMessage(err, 'Failed to load Faculty dashboard.');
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
        title="Unable to load Faculty Dashboard"
        message={loadError || 'The SMART-ATTEND server could not be reached. Please try again.'}
        onRetry={load}
        theme="faculty"
      />
    );
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={`Welcome, ${data.fullName}`}
        subtitle={`Faculty ID: ${data.facultyId} · ${data.designation} · ${data.departmentName}`}
        actions={
          <>
            <Button theme="faculty" onClick={() => navigate('/faculty/mark-attendance')}>
              <ClipboardCheck className="h-4 w-4" /> Mark Attendance
            </Button>
            <Button variant="secondary" onClick={() => navigate('/faculty/qr-attendance')}>
              <QrCode className="h-4 w-4 text-emerald-600" /> Launch QR Session
            </Button>
          </>
        }
      />

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
        <StatCard title="Assigned Subjects" value={data.assignedSubjectsCount} icon={BookOpen} accent="emerald" />
        <StatCard title="Assigned Sections" value={data.assignedSectionsCount} icon={Layers} accent="emerald" />
        <StatCard title="Today's Classes" value={data.todayClassesCount} icon={Clock} accent="navy" />
        <StatCard title="Completed Sessions" value={data.completedSessionsCount} icon={CalendarCheck} accent="emerald" />
        <StatCard title="Avg Class Attendance" value={`${data.averageClassAttendance}%`} icon={TrendingUp} accent="emerald" subtitle={`${data.pendingTodayCount} pending today`} />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card className="p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h3 className="font-display font-bold text-sm">Today's Scheduled Classes</h3>
            <button onClick={() => navigate('/faculty/timetable')} className="text-xs font-semibold text-emerald-700 hover:underline">
              Full Timetable
            </button>
          </div>
          {data.todayTimetable.length === 0 ? (
            <p className="text-xs text-slate-400 py-6 text-center">No scheduled timetable slots for today.</p>
          ) : (
            <div className="space-y-3">
              {data.todayTimetable.map((t) => (
                <div key={t.id} className="rounded-xl border border-slate-200 dark:border-slate-800 p-3.5 flex flex-wrap items-center justify-between gap-2">
                  <div className="min-w-0">
                    <p className="text-sm font-bold">{t.subjectName} ({t.subjectCode})</p>
                    <p className="text-xs text-slate-500">{t.departmentCode} · Sem {t.semesterNumber} Sec {t.sectionName} · Room {t.classroom}</p>
                  </div>
                  <Badge variant="emerald">{String(t.startTime).slice(0, 5)} – {String(t.endTime).slice(0, 5)}</Badge>
                </div>
              ))}
            </div>
          )}
        </Card>

        <Card className="p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h3 className="font-display font-bold text-sm">Recent Attendance Sessions</h3>
            <button onClick={() => navigate('/faculty/ai-assistant')} className="inline-flex items-center gap-1 text-xs font-semibold text-emerald-700 hover:underline">
              <Sparkles className="h-3.5 w-3.5" /> AI Summary
            </button>
          </div>
          {data.recentSessions.length === 0 ? (
            <p className="text-xs text-slate-400 py-6 text-center">No sessions marked yet.</p>
          ) : (
            <div className="divide-y divide-slate-100 dark:divide-slate-800">
              {data.recentSessions.map((s) => (
                <div key={s.id} className="py-2.5 flex flex-wrap items-center justify-between gap-2 text-xs">
                  <div className="min-w-0">
                    <p className="font-bold text-slate-900 dark:text-white">{s.subjectName} ({s.departmentCode} S{s.semesterNumber}-{s.sectionName})</p>
                    <p className="text-slate-500">{s.sessionDate} · {s.topic || 'Lecture'}</p>
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    <Badge variant="emerald">{s.presentCount} P</Badge>
                    <Badge variant="red">{s.absentCount} A</Badge>
                  </div>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
