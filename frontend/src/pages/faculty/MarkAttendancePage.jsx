import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CheckCheck, Search, Save, CheckCircle2 } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, Badge, PageHeader, Input, Select, Skeleton } from '../../components/ui/UI';
import { useToast } from '../../context/ToastContext';

export function MarkAttendancePage() {
  const [searchParams] = useSearchParams();
  const [assignments, setAssignments] = useState([]);
  const [assignmentId, setAssignmentId] = useState(searchParams.get('assignmentId') || '');
  const [students, setStudents] = useState([]);
  const [statuses, setStatuses] = useState({});
  const [search, setSearch] = useState('');
  const [sessionDate, setSessionDate] = useState(new Date().toISOString().slice(0, 10));
  const [startTime, setStartTime] = useState('09:00');
  const [endTime, setEndTime] = useState('10:00');
  const [topic, setTopic] = useState('');
  const [room, setRoom] = useState('CS-201');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [confirmation, setConfirmation] = useState(null);
  const { addToast } = useToast();

  useEffect(() => {
    api.get('/faculty/assignments').then((r) => {
      setAssignments(r.data);
      if (!assignmentId && r.data[0]) setAssignmentId(String(r.data[0].id));
    }).finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    if (!assignmentId) return;
    setConfirmation(null);
    api.get(`/faculty/students?assignmentId=${assignmentId}`).then((r) => {
      setStudents(r.data);
      const init = {};
      r.data.forEach((s) => { init[s.id] = 'PRESENT'; });
      setStatuses(init);
    });
  }, [assignmentId]);

  const markAllPresent = () => {
    const next = {};
    students.forEach((s) => { next[s.id] = 'PRESENT'; });
    setStatuses(next);
  };

  const toggleStatus = (studentDbId, val) => {
    setStatuses((prev) => ({ ...prev, [studentDbId]: val }));
  };

  const handleSave = async () => {
    if (!assignmentId || students.length === 0) return;
    setSaving(true);
    try {
      const res = await api.post('/attendance/mark', {
        facultyAssignmentId: Number(assignmentId),
        sessionDate,
        startTime: `${startTime}:00`,
        endTime: `${endTime}:00`,
        topic: topic || 'Classroom Session',
        room,
        records: students.map((s) => ({
          studentDbId: s.id,
          status: statuses[s.id] || 'PRESENT',
          remarks: statuses[s.id] === 'ABSENT' ? 'Absent in class' : 'Present',
        })),
      });
      setConfirmation(res.data);
      addToast('Attendance saved successfully');
    } catch (err) {
      addToast(err.response?.data?.message || 'Failed to save attendance', 'error');
    } finally {
      setSaving(false);
    }
  };

  const filtered = students.filter((s) =>
    !search.trim() ||
    s.fullName.toLowerCase().includes(search.toLowerCase()) ||
    s.studentId.toLowerCase().includes(search.toLowerCase())
  );

  const presentCount = Object.values(statuses).filter((v) => v === 'PRESENT').length;
  const absentCount = Object.values(statuses).filter((v) => v === 'ABSENT').length;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Mark Class Attendance"
        subtitle="Select your allocated subject & section to record attendance"
        actions={
          <Button theme="faculty" onClick={handleSave} loading={saving} disabled={!students.length}>
            <Save className="h-4 w-4" /> Save Attendance
          </Button>
        }
      />

      {confirmation && (
        <Card className="p-4 border-emerald-300 bg-emerald-50 dark:bg-emerald-950/40 flex items-center justify-between">
          <div className="flex items-center gap-2.5 text-sm font-semibold text-emerald-800 dark:text-emerald-200">
            <CheckCircle2 className="h-5 w-5" />
            <span>Session #{confirmation.sessionId} saved! Present: {confirmation.presentCount}, Absent: {confirmation.absentCount}</span>
          </div>
        </Card>
      )}

      <Card className="p-5 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
        <Select label="Allocated Subject & Section" value={assignmentId} onChange={(e) => setAssignmentId(e.target.value)} className="lg:col-span-2">
          {assignments.map((a) => (
            <option key={a.id} value={a.id}>
              {a.subjectCode} {a.subjectName} — {a.departmentCode} S{a.semesterNumber}-{a.sectionName}
            </option>
          ))}
        </Select>
        <Input label="Session Date" type="date" value={sessionDate} onChange={(e) => setSessionDate(e.target.value)} />
        <Input label="Topic" placeholder="Lecture topic" value={topic} onChange={(e) => setTopic(e.target.value)} />
        <Input label="Classroom" value={room} onChange={(e) => setRoom(e.target.value)} />
      </Card>

      <Card className="overflow-hidden">
        <div className="p-4 border-b border-slate-100 dark:border-slate-800 flex flex-wrap items-center justify-between gap-3">
          <div className="relative max-w-xs w-full">
            <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search student ID or name..."
              className="w-full rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-800 pl-9 pr-3 py-1.5 text-sm"
            />
          </div>
          <div className="flex flex-wrap items-center gap-3">
            <Badge variant="emerald">Present: {presentCount}</Badge>
            <Badge variant="red">Absent: {absentCount}</Badge>
            <Button size="sm" variant="secondary" onClick={markAllPresent}>
              <CheckCheck className="h-4 w-4 text-emerald-600" /> Mark All Present
            </Button>
          </div>
        </div>

        {loading ? <div className="p-6"><Skeleton className="h-40" /></div> : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-100 dark:border-slate-800 bg-slate-50 dark:bg-slate-800/40 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                  <th className="px-4 py-3">Student ID</th>
                  <th className="px-4 py-3">Student Name</th>
                  <th className="px-4 py-3">Selection</th>
                  <th className="px-4 py-3">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800 text-sm">
                {filtered.map((s) => {
                  const st = statuses[s.id] || 'PRESENT';
                  return (
                    <tr key={s.id} className="hover:bg-slate-50/70 dark:hover:bg-slate-800/30">
                      <td className="px-4 py-3 font-mono font-bold text-emerald-700 dark:text-emerald-400">{s.studentId}</td>
                      <td className="px-4 py-3 font-medium">{s.fullName}</td>
                      <td className="px-4 py-3">
                        <div className="inline-flex rounded-xl border border-slate-200 dark:border-slate-700 overflow-hidden">
                          <button
                            type="button"
                            onClick={() => toggleStatus(s.id, 'PRESENT')}
                            className={`px-3 py-1 text-xs font-semibold ${st === 'PRESENT' ? 'bg-emerald-600 text-white' : 'bg-white dark:bg-slate-900 text-slate-600'}`}
                          >
                            Present
                          </button>
                          <button
                            type="button"
                            onClick={() => toggleStatus(s.id, 'ABSENT')}
                            className={`px-3 py-1 text-xs font-semibold ${st === 'ABSENT' ? 'bg-red-600 text-white' : 'bg-white dark:bg-slate-900 text-slate-600'}`}
                          >
                            Absent
                          </button>
                        </div>
                      </td>
                      <td className="px-4 py-3">
                        <Badge variant={st === 'PRESENT' ? 'emerald' : 'red'}>{st}</Badge>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}
