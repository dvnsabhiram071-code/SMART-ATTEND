import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BookOpen, Users, ClipboardCheck, AlertTriangle } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, Badge, PageHeader, Skeleton } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { TimetableGrid } from '../../components/shared/TimetableGrid';
import { SettingsView } from '../../components/shared/SettingsView';

export function FacultyProfilePage() {
  const [profile, setProfile] = useState(null);
  useEffect(() => { api.get('/faculty/profile').then((r) => setProfile(r.data)); }, []);

  return (
    <div className="space-y-6">
      <PageHeader title="My Faculty Profile" subtitle="Institutional credentials and security settings" />
      {profile ? (
        <Card className="p-6 grid grid-cols-1 sm:grid-cols-3 gap-4 text-sm">
          <div><span className="text-xs text-slate-400 block">Faculty ID</span><strong className="font-mono text-emerald-700">{profile.facultyId}</strong></div>
          <div><span className="text-xs text-slate-400 block">Full Name</span><strong>{profile.fullName}</strong></div>
          <div><span className="text-xs text-slate-400 block">Email</span><strong>{profile.email}</strong></div>
          <div><span className="text-xs text-slate-400 block">Mobile</span><strong>{profile.mobileNumber}</strong></div>
          <div><span className="text-xs text-slate-400 block">Department</span><strong>{profile.departmentName}</strong></div>
          <div><span className="text-xs text-slate-400 block">Designation</span><strong>{profile.designation}</strong></div>
        </Card>
      ) : <Skeleton className="h-32" />}
      <SettingsView roleTheme="faculty" />
    </div>
  );
}

export function FacultySubjectsPage() {
  const [assignments, setAssignments] = useState([]);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  useEffect(() => {
    api.get('/faculty/assignments').then((r) => setAssignments(r.data)).finally(() => setLoading(false));
  }, []);

  return (
    <div className="space-y-6">
      <PageHeader title="My Allocated Subjects" subtitle="Subjects assigned to you by Kishkinda University Administration" />
      {loading ? <Skeleton className="h-40" /> : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
          {assignments.map((a) => (
            <Card key={a.id} hover className="p-5 space-y-3 border-t-4 border-t-emerald-600">
              <div className="flex items-start justify-between">
                <div>
                  <Badge variant="emerald">{a.subjectCode}</Badge>
                  <h3 className="font-display font-bold text-base mt-2">{a.subjectName}</h3>
                </div>
                <BookOpen className="h-5 w-5 text-emerald-600" />
              </div>
              <p className="text-xs text-slate-500">
                {a.departmentCode} · {a.semesterNumber}th Semester · Section {a.sectionName}
              </p>
              <div className="pt-2 flex gap-2">
                <Button size="sm" theme="faculty" onClick={() => navigate(`/faculty/mark-attendance?assignmentId=${a.id}`)}>
                  <ClipboardCheck className="h-3.5 w-3.5" /> Mark Attendance
                </Button>
              </div>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}

export function FacultySectionsPage() {
  const [assignments, setAssignments] = useState([]);
  const [students, setStudents] = useState([]);
  const [selected, setSelected] = useState(null);

  useEffect(() => {
    api.get('/faculty/assignments').then((r) => {
      setAssignments(r.data);
      if (r.data[0]) loadSectionStudents(r.data[0]);
    });
  }, []);

  const loadSectionStudents = async (a) => {
    setSelected(a);
    const res = await api.get(`/faculty/students?assignmentId=${a.id}`);
    setStudents(res.data);
  };

  return (
    <div className="space-y-6">
      <PageHeader title="My Assigned Sections" subtitle="View enrolled students and attendance summary for your allocated sections" />
      <div className="flex flex-wrap gap-2">
        {assignments.map((a) => (
          <button
            key={a.id}
            onClick={() => loadSectionStudents(a)}
            className={`px-4 py-2 rounded-xl text-xs font-semibold ${
              selected?.id === a.id
                ? 'bg-emerald-600 text-white'
                : 'bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800'
            }`}
          >
            {a.departmentCode} S{a.semesterNumber}-{a.sectionName} ({a.subjectCode})
          </button>
        ))}
      </div>
      <DataTable
        data={students}
        columns={[
          { header: 'Student ID', accessor: 'studentId', render: (r) => <span className="font-mono font-bold text-emerald-700">{r.studentId}</span> },
          { header: 'Name', accessor: 'fullName' },
          { header: 'Email', accessor: 'email' },
          { header: 'Mobile', accessor: 'mobileNumber' },
          { header: 'Overall Attendance', render: (r) => <Badge variant={r.attendancePercentage < 75 ? 'red' : 'emerald'}>{r.attendancePercentage}%</Badge> },
        ]}
      />
    </div>
  );
}

export function FacultyTimetablePage() {
  const [slots, setSlots] = useState([]);
  useEffect(() => { api.get('/faculty/timetable').then((r) => setSlots(r.data)); }, []);
  return (
    <div className="space-y-6">
      <PageHeader title="My Weekly Timetable" subtitle="Your scheduled classes across the week" />
      <TimetableGrid slots={slots} showFaculty={false} />
    </div>
  );
}

export function FacultyStudentsPage() {
  const [students, setStudents] = useState([]);
  const [loading, setLoading] = useState(true);
  useEffect(() => {
    api.get('/faculty/students').then((r) => setStudents(r.data)).finally(() => setLoading(false));
  }, []);

  return (
    <div className="space-y-6">
      <PageHeader title="Assigned Students Directory" subtitle="Students enrolled across your allocated classes" />
      <DataTable
        loading={loading}
        data={students}
        searchPlaceholder="Search student by ID or name..."
        columns={[
          { header: 'Student ID', accessor: 'studentId', sortKey: 'studentId', render: (r) => <span className="font-mono font-bold text-emerald-700">{r.studentId}</span> },
          { header: 'Name', accessor: 'fullName', sortKey: 'fullName' },
          { header: 'Class', render: (r) => `${r.departmentCode} · S${r.semesterNumber}-${r.sectionName}` },
          { header: 'Email', accessor: 'email' },
          { header: 'Overall %', accessor: 'attendancePercentage', sortKey: 'attendancePercentage', render: (r) => <span className="font-bold">{r.attendancePercentage}%</span> },
          { header: 'Alert', render: (r) => r.attendancePercentage < 75 ? <Badge variant="red"><AlertTriangle className="h-3 w-3" /> Low</Badge> : <Badge variant="emerald">Good</Badge> },
        ]}
      />
    </div>
  );
}
