import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Users, GraduationCap, Building2, BookOpen, Layers, UserCheck, UserX,
  TrendingUp, AlertTriangle, Plus, Sparkles, FileSpreadsheet, Bell
} from 'lucide-react';
import {
  ResponsiveContainer, LineChart, Line, BarChart, Bar, PieChart, Pie, Cell,
  XAxis, YAxis, CartesianGrid, Tooltip, Legend
} from 'recharts';
import api, { executeWithColdStartRecovery, getFriendlyErrorMessage } from '../../api/client';
import { Card, StatCard, Button, Badge, PageHeader, Select, Skeleton, ConnectionErrorState } from '../../components/ui/UI';
import { useToast } from '../../context/ToastContext';

export function AdminDashboard() {
  const [data, setData] = useState(null);
  const [years, setYears] = useState([]);
  const [selectedYear, setSelectedYear] = useState('');
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const abortRef = useRef(null);
  const { addToast } = useToast();
  const navigate = useNavigate();

  const load = useCallback(async (yearId, { fetchYears = false } = {}) => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setLoadError('');
    try {
      const [dashRes, ayRes] = await executeWithColdStartRecovery(
        ({ timeout, signal }) =>
          Promise.all([
            api.get(`/admin/dashboard${yearId ? `?academicYearId=${yearId}` : ''}`, { timeout, signal }),
            fetchYears ? api.get('/academic-years', { timeout, signal }) : Promise.resolve(null),
          ]),
        { maxWaitMs: 60000, requestTimeoutMs: 20000, initialBackoffMs: 2500, maxBackoffMs: 12000, signal: controller.signal }
      );
      if (controller.signal.aborted || abortRef.current !== controller) return;
      setData(dashRes.data);
      if (ayRes) setYears(ayRes.data);
    } catch (err) {
      if (controller.signal.aborted || err?.code === 'ERR_CANCELED' || abortRef.current !== controller) return;
      const msg = getFriendlyErrorMessage(err, 'Failed to load Admin dashboard.');
      setLoadError(msg);
      addToast(msg, 'error');
    } finally {
      if (abortRef.current === controller && !controller.signal.aborted) {
        setLoading(false);
      }
    }
  }, [addToast]);

  useEffect(() => {
    load(selectedYear, { fetchYears: years.length === 0 });
  }, [selectedYear, load]);

  useEffect(() => () => abortRef.current?.abort(), []);

  if (loading && !data) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-12 w-64" />
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
          {[...Array(5)].map((_, i) => <Skeleton key={i} className="h-28" />)}
        </div>
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <Skeleton className="h-80" />
          <Skeleton className="h-80" />
        </div>
      </div>
    );
  }

  if (!data) {
    return (
      <ConnectionErrorState
        title="Unable to load Admin Dashboard"
        message={loadError || 'The SMART-ATTEND server could not be reached. Please try again.'}
        onRetry={() => load(selectedYear, { fetchYears: years.length === 0 })}
        theme="admin"
      />
    );
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title="Welcome, University Administrator"
        subtitle={`Kishkinda University, Ballari · Academic Year ${data.activeAcademicYear}`}
        actions={
          <div className="flex flex-wrap items-center gap-2.5">
            <Select value={selectedYear} onChange={(e) => setSelectedYear(e.target.value)} className="w-full sm:w-44">
              <option value="">Active Year ({data.activeAcademicYear})</option>
              {years.map((y) => <option key={y.id} value={y.id}>{y.yearLabel}</option>)}
            </Select>
            <Button theme="admin" onClick={() => navigate('/admin/students')}>
              <Plus className="h-4 w-4" /> Add Student
            </Button>
            <Button variant="secondary" onClick={() => navigate('/admin/reports')}>
              <FileSpreadsheet className="h-4 w-4" /> Reports
            </Button>
          </div>
        }
      />

      {/* 9 KPI Metrics */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-5 gap-4">
        <StatCard title="Total Students" value={data.totalStudents} icon={GraduationCap} accent="blue" />
        <StatCard title="Total Faculty" value={data.totalFaculty} icon={Users} accent="navy" />
        <StatCard title="Departments" value={data.totalDepartments} icon={Building2} accent="blue" />
        <StatCard title="Subjects" value={data.totalSubjects} icon={BookOpen} accent="navy" />
        <StatCard title="Sections" value={data.totalSections} icon={Layers} accent="blue" />
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard title="Today's Present" value={data.todayPresent} icon={UserCheck} accent="emerald" subtitle="Marked today" />
        <StatCard title="Today's Absent" value={data.todayAbsent} icon={UserX} accent="red" subtitle="Absent today" />
        <StatCard title="Overall Attendance" value={`${data.overallAttendancePercentage}%`} icon={TrendingUp} accent="blue" subtitle={`Target >= ${data.threshold}%`} />
        <StatCard title={`Below ${data.threshold}%`} value={data.studentsBelowThreshold} icon={AlertTriangle} accent="amber" subtitle="Need intervention" />
      </div>

      {/* Charts */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card className="p-5 lg:col-span-2">
          <h3 className="font-display font-bold text-sm mb-4">Daily Attendance Trend (Last 10 Days)</h3>
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={data.dailyTrend}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" />
                <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip />
                <Legend />
                <Line type="monotone" dataKey="present" name="Present" stroke="#10B981" strokeWidth={2.5} dot={{ r: 3 }} />
                <Line type="monotone" dataKey="absent" name="Absent" stroke="#EF4444" strokeWidth={2} dot={{ r: 3 }} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card className="p-5">
          <h3 className="font-display font-bold text-sm mb-4">Attendance Distribution</h3>
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie data={data.distribution} dataKey="count" nameKey="label" innerRadius={58} outerRadius={88} paddingAngle={3}>
                  {data.distribution.map((entry, idx) => (
                    <Cell key={idx} fill={entry.color} />
                  ))}
                </Pie>
                <Tooltip />
                <Legend />
              </PieChart>
            </ResponsiveContainer>
          </div>
        </Card>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card className="p-5 lg:col-span-2">
          <h3 className="font-display font-bold text-sm mb-4">Department Comparison (%)</h3>
          {data.departmentComparison.length === 0 ? (
            <div className="h-64 flex items-center justify-center text-xs text-slate-400">
              No departments created yet. Add departments in Academic Management to compare attendance.
            </div>
          ) : (
            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data.departmentComparison}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" />
                  <XAxis dataKey="departmentCode" tick={{ fontSize: 12 }} />
                  <YAxis domain={[0, 100]} tick={{ fontSize: 11 }} />
                  <Tooltip />
                  <Bar dataKey="attendancePercentage" name="Attendance %" fill="#1D4ED8" radius={[8, 8, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </Card>

        <Card className="p-5 space-y-4">
          <h3 className="font-display font-bold text-sm">Quick Actions</h3>
          <div className="grid grid-cols-1 gap-2.5">
            <Button variant="secondary" className="justify-start" onClick={() => navigate('/admin/allocations')}>
              <Users className="h-4 w-4 text-blue-600" /> Allocate Faculty to Classes
            </Button>
            <Button variant="secondary" className="justify-start" onClick={() => navigate('/admin/timetable')}>
              <Layers className="h-4 w-4 text-indigo-600" /> Manage Weekly Timetable
            </Button>
            <Button variant="secondary" className="justify-start" onClick={() => navigate('/admin/low-attendance')}>
              <Bell className="h-4 w-4 text-amber-600" /> Review Low Attendance Alerts
            </Button>
            <Button variant="secondary" className="justify-start" onClick={() => navigate('/admin/ai-analytics')}>
              <Sparkles className="h-4 w-4 text-emerald-600" /> Open Groq AI Analytics
            </Button>
          </div>
        </Card>
      </div>

      {/* Low Attendance Alerts + Recent Activities */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card className="p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="font-display font-bold text-sm">Low Attendance Alerts (&lt; {data.threshold}%)</h3>
            <button onClick={() => navigate('/admin/low-attendance')} className="text-xs font-semibold text-blue-600 hover:underline">
              View All
            </button>
          </div>
          {data.lowAttendanceAlerts.length === 0 ? (
            <p className="text-xs text-slate-400 py-4">
              {data.totalStudents === 0 ? 'No students enrolled yet.' : 'All students currently meet the attendance threshold.'}
            </p>
          ) : (
            <div className="divide-y divide-slate-100 dark:divide-slate-800">
              {data.lowAttendanceAlerts.map((s) => (
                <div key={s.studentDbId} className="py-2.5 flex items-center justify-between text-xs">
                  <div>
                    <p className="font-bold text-slate-900 dark:text-white">{s.fullName} ({s.studentId})</p>
                    <p className="text-slate-500">{s.departmentCode} · Sem {s.semesterNumber}-{s.sectionName}</p>
                  </div>
                  <Badge variant="red">{s.percentage}%</Badge>
                </div>
              ))}
            </div>
          )}
        </Card>

        <Card className="p-5 space-y-3">
          <h3 className="font-display font-bold text-sm">Recent Campus Activities</h3>
          {data.recentActivities.length === 0 ? (
            <p className="text-xs text-slate-400 py-4">No class sessions or audit logs recorded yet.</p>
          ) : (
            <div className="divide-y divide-slate-100 dark:divide-slate-800">
              {data.recentActivities.map((act, i) => (
                <div key={i} className="py-2.5 flex items-start justify-between gap-3 text-xs">
                  <div>
                    <p className="font-semibold text-slate-900 dark:text-white">{act.title}</p>
                    <p className="text-slate-500">{act.subtitle}</p>
                  </div>
                  <Badge variant={act.category === 'AUDIT' ? 'amber' : act.category === 'QR' ? 'emerald' : 'blue'}>
                    {act.category}
                  </Badge>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
