import React, { useEffect, useMemo, useState } from 'react';
import { ChevronLeft, ChevronRight, Percent, CheckCircle2, XCircle, Calendar as CalIcon } from 'lucide-react';
import { ResponsiveContainer, AreaChart, Area, XAxis, YAxis, CartesianGrid, Tooltip } from 'recharts';
import api from '../../api/client';
import { Card, StatCard, Badge, StatusBadge, PageHeader, Select, Skeleton } from '../../components/ui/UI';
import { SettingsView } from '../../components/shared/SettingsView';

export function StudentProfilePage() {
  const [profile, setProfile] = useState(null);
  useEffect(() => { api.get('/student/profile').then((r) => setProfile(r.data)); }, []);
  return (
    <div className="space-y-6">
      <PageHeader title="My Student Profile" subtitle="Official university enrollment details and password settings" />
      {profile ? (
        <Card className="p-6 grid grid-cols-1 sm:grid-cols-3 gap-4 text-sm">
          <div><span className="text-xs text-slate-400 block">Student ID</span><strong className="font-mono text-violet-700">{profile.studentId}</strong></div>
          <div><span className="text-xs text-slate-400 block">Full Name</span><strong>{profile.fullName}</strong></div>
          <div><span className="text-xs text-slate-400 block">Email</span><strong>{profile.email}</strong></div>
          <div><span className="text-xs text-slate-400 block">Mobile</span><strong>{profile.mobileNumber}</strong></div>
          <div><span className="text-xs text-slate-400 block">Gender</span><strong>{profile.gender}</strong></div>
          <div><span className="text-xs text-slate-400 block">Date of Birth</span><strong>{profile.dateOfBirth || 'N/A'}</strong></div>
          <div><span className="text-xs text-slate-400 block">Admission Year</span><strong>{profile.admissionYear}</strong></div>
          <div><span className="text-xs text-slate-400 block">Department</span><strong>{profile.departmentName}</strong></div>
          <div><span className="text-xs text-slate-400 block">Semester & Section</span><strong>Sem {profile.semesterNumber} · Sec {profile.sectionName}</strong></div>
        </Card>
      ) : <Skeleton className="h-36" />}
      <SettingsView roleTheme="student" />
    </div>
  );
}

export function StudentMyAttendancePage() {
  const [data, setData] = useState(null);
  useEffect(() => { api.get('/student/dashboard').then((r) => setData(r.data)); }, []);
  if (!data) return <Skeleton className="h-64" />;

  return (
    <div className="space-y-6">
      <PageHeader title="My Attendance Overview" subtitle="Overall attendance performance and monthly trend" />
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <StatCard title="Overall Percentage" value={`${data.overallPercentage}%`} icon={Percent} accent="violet" />
        <StatCard title="Present" value={data.presentClasses} icon={CheckCircle2} accent="emerald" />
        <StatCard title="Absent" value={data.absentClasses} icon={XCircle} accent="red" />
        <StatCard title="Total Conducted" value={data.totalClasses} icon={CalIcon} accent="navy" />
      </div>
      <Card className="p-5">
        <h3 className="font-display font-bold text-sm mb-4">Monthly Attendance Trend</h3>
        <div className="h-72">
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={data.monthlyTrend}>
              <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" />
              <XAxis dataKey="month" tick={{ fontSize: 11 }} />
              <YAxis domain={[0, 100]} tick={{ fontSize: 11 }} />
              <Tooltip />
              <Area type="monotone" dataKey="percentage" stroke="#7C3AED" fill="#DDD6FE" strokeWidth={2.5} />
            </AreaChart>
          </ResponsiveContainer>
        </div>
      </Card>
    </div>
  );
}

export function StudentSubjectsPage() {
  const [data, setData] = useState(null);
  useEffect(() => { api.get('/student/dashboard').then((r) => setData(r.data)); }, []);
  if (!data) return <Skeleton className="h-64" />;

  return (
    <div className="space-y-6">
      <PageHeader title="Subject-wise Attendance" subtitle="Detailed breakdown per subject and classes needed for 75%" />
      <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
        {data.subjectSummaries.map((sub) => (
          <Card key={sub.subjectId} className="p-5 space-y-3">
            <div className="flex items-start justify-between">
              <div>
                <Badge variant="violet">{sub.subjectCode}</Badge>
                <h3 className="font-display font-bold text-lg mt-1.5">{sub.subjectName}</h3>
              </div>
              <Badge variant={sub.belowThreshold ? 'red' : 'emerald'}>{sub.percentage}%</Badge>
            </div>
            <div className="h-2.5 w-full rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
              <div className={`h-full rounded-full ${sub.belowThreshold ? 'bg-red-500' : 'bg-violet-600'}`} style={{ width: `${Math.min(100, sub.percentage)}%` }} />
            </div>
            <div className="grid grid-cols-3 gap-2 text-center pt-2 text-xs">
              <div className="rounded-xl bg-emerald-50 dark:bg-emerald-950/40 p-2"><strong className="block text-emerald-700">{sub.present}</strong>Present</div>
              <div className="rounded-xl bg-red-50 dark:bg-red-950/40 p-2"><strong className="block text-red-700">{sub.absent}</strong>Absent</div>
              <div className="rounded-xl bg-slate-100 dark:bg-slate-800 p-2"><strong className="block">{sub.total}</strong>Conducted</div>
            </div>
            {sub.belowThreshold && (
              <p className="text-xs font-semibold text-red-600">
                Attend {sub.classesNeededFor75} consecutive classes in this subject to reach 75%.
              </p>
            )}
          </Card>
        ))}
      </div>
    </div>
  );
}

export function StudentCalendarPage() {
  const [records, setRecords] = useState([]);
  const [currentMonth, setCurrentMonth] = useState(() => {
    const d = new Date();
    return new Date(d.getFullYear(), d.getMonth(), 1);
  });
  const [subjectFilter, setSubjectFilter] = useState('');
  const [selectedDay, setSelectedDay] = useState(null);

  useEffect(() => {
    api.get('/student/attendance').then((r) => setRecords(r.data));
  }, []);

  const subjects = useMemo(() => {
    const map = new Map();
    records.forEach((r) => map.set(r.subjectCode, r.subjectName));
    return Array.from(map.entries());
  }, [records]);

  const filtered = useMemo(() =>
    records.filter((r) => !subjectFilter || r.subjectCode === subjectFilter),
  [records, subjectFilter]);

  const year = currentMonth.getFullYear();
  const month = currentMonth.getMonth();
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const firstWeekday = new Date(year, month, 1).getDay();

  const recordsByDate = useMemo(() => {
    const map = {};
    filtered.forEach((r) => {
      if (!map[r.sessionDate]) map[r.sessionDate] = [];
      map[r.sessionDate].push(r);
    });
    return map;
  }, [filtered]);

  const changeMonth = (delta) => {
    setCurrentMonth(new Date(year, month + delta, 1));
    setSelectedDay(null);
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Interactive Attendance Calendar"
        subtitle="Green indicates present, red indicates absent, neutral indicates holidays or no classes"
        actions={
          <Select value={subjectFilter} onChange={(e) => setSubjectFilter(e.target.value)} className="w-56">
            <option value="">All Subjects</option>
            {subjects.map(([code, name]) => <option key={code} value={code}>{code} — {name}</option>)}
          </Select>
        }
      />

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card className="p-5 lg:col-span-2 space-y-4">
          <div className="flex items-center justify-between">
            <button onClick={() => changeMonth(-1)} className="p-2 rounded-xl border border-slate-200 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-slate-800">
              <ChevronLeft className="h-4 w-4" />
            </button>
            <h3 className="font-display font-bold text-base">
              {currentMonth.toLocaleString('default', { month: 'long', year: 'numeric' })}
            </h3>
            <button onClick={() => changeMonth(1)} className="p-2 rounded-xl border border-slate-200 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-slate-800">
              <ChevronRight className="h-4 w-4" />
            </button>
          </div>

          <div className="grid grid-cols-7 gap-2 text-center text-[11px] font-bold text-slate-400 uppercase">
            {['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'].map((d) => <div key={d}>{d}</div>)}
          </div>

          <div className="grid grid-cols-7 gap-2">
            {[...Array(firstWeekday)].map((_, i) => <div key={`e-${i}`} />)}
            {[...Array(daysInMonth)].map((_, idx) => {
              const dayNum = idx + 1;
              const iso = `${year}-${String(month + 1).padStart(2, '0')}-${String(dayNum).padStart(2, '0')}`;
              const dayRecs = recordsByDate[iso] || [];
              const hasAbsent = dayRecs.some((r) => r.status === 'ABSENT');
              const hasPresent = dayRecs.some((r) => r.status === 'PRESENT' || r.status === 'LATE');

              let tone = 'bg-slate-100 text-slate-700 dark:bg-slate-800/70 dark:text-slate-300';
              if (dayRecs.length > 0) {
                if (hasAbsent && !hasPresent) tone = 'bg-red-100 text-red-900 border-red-300 dark:bg-red-950/70 dark:text-red-200';
                else if (hasAbsent && hasPresent) tone = 'bg-amber-100 text-amber-900 border-amber-300';
                else tone = 'bg-emerald-100 text-emerald-900 border-emerald-300 dark:bg-emerald-950/70 dark:text-emerald-200';
              }

              return (
                <button
                  key={iso}
                  onClick={() => setSelectedDay({ iso, recs: dayRecs })}
                  className={`h-12 rounded-xl border text-xs font-bold flex flex-col items-center justify-center transition-all ${tone} ${
                    selectedDay?.iso === iso ? 'ring-2 ring-violet-600' : 'border-transparent'
                  }`}
                >
                  <span>{dayNum}</span>
                  {dayRecs.length > 0 && <span className="text-[9px] font-medium">{dayRecs.length} cls</span>}
                </button>
              );
            })}
          </div>
        </Card>

        <Card className="p-5 space-y-3">
          <h3 className="font-display font-bold text-sm">
            {selectedDay ? `Classes on ${selectedDay.iso}` : 'Select a date'}
          </h3>
          {!selectedDay ? (
            <p className="text-xs text-slate-400">Click any date on the calendar to inspect subject attendance details.</p>
          ) : selectedDay.recs.length === 0 ? (
            <p className="text-xs text-slate-400">No conducted classes recorded on this date.</p>
          ) : (
            <div className="space-y-2.5">
              {selectedDay.recs.map((r) => (
                <div key={r.id} className="rounded-xl border border-slate-200 dark:border-slate-800 p-3 space-y-1">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold">{r.subjectName}</span>
                    <StatusBadge status={r.status} />
                  </div>
                  <p className="text-[11px] text-slate-500">{r.facultyName} · {r.topic || 'Session'}</p>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
