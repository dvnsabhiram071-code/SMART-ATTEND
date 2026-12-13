import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BookOpen, Layers, CalendarCheck, ClipboardCheck, Clock, QrCode, Sparkles, TrendingUp } from 'lucide-react';
import api from '../../api/client';
import { Card, StatCard, Button, Badge, PageHeader, Skeleton } from '../../components/ui/UI';
import { useToast } from '../../context/ToastContext';

export function FacultyDashboard() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const { addToast } = useToast();
  const navigate = useNavigate();

  useEffect(() => {
    api.get('/faculty/dashboard')
      .then((res) => setData(res.data))
      .catch(() => addToast('Failed to load Faculty dashboard', 'error'))
      .finally(() => setLoading(false));
  }, []);

  if (loading || !data) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-12 w-72" />
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {[...Array(4)].map((_, i) => <Skeleton key={i} className="h-28" />)}
        </div>
      </div>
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
                <div key={t.id} className="rounded-xl border border-slate-200 dark:border-slate-800 p-3.5 flex items-center justify-between">
                  <div>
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
                <div key={s.id} className="py-2.5 flex items-center justify-between text-xs">
                  <div>
                    <p className="font-bold text-slate-900 dark:text-white">{s.subjectName} ({s.departmentCode} S{s.semesterNumber}-{s.sectionName})</p>
                    <p className="text-slate-500">{s.sessionDate} · {s.topic || 'Lecture'}</p>
                  </div>
                  <div className="flex items-center gap-2">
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
