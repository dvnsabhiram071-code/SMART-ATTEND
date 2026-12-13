import React, { useEffect, useState } from 'react';
import { Check, X, History } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, StatusBadge, PageHeader, Select, Input, StatCard } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { useToast } from '../../context/ToastContext';

export function AdminAttendancePage() {
  const [tab, setTab] = useState('records');
  const [records, setRecords] = useState([]);
  const [corrections, setCorrections] = useState([]);
  const [audits, setAudits] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [subjects, setSubjects] = useState([]);
  const [filters, setFilters] = useState({ departmentId: '', subjectId: '', startDate: '', endDate: '', status: '' });
  const [loading, setLoading] = useState(true);
  const { addToast } = useToast();

  const loadLookups = async () => {
    const [d, s] = await Promise.all([api.get('/departments'), api.get('/subjects')]);
    setDepartments(d.data);
    setSubjects(s.data);
  };

  const loadRecords = async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams();
      if (filters.departmentId) params.append('departmentId', filters.departmentId);
      if (filters.subjectId) params.append('subjectId', filters.subjectId);
      if (filters.startDate) params.append('startDate', filters.startDate);
      if (filters.endDate) params.append('endDate', filters.endDate);
      const [attRes, corRes, audRes] = await Promise.all([
        api.get(`/attendance?${params.toString()}`),
        api.get('/admin/attendance/corrections'),
        api.get('/admin/audit-logs'),
      ]);
      const filteredStatus = filters.status ? attRes.data.filter((r) => r.status === filters.status) : attRes.data;
      setRecords(filteredStatus);
      setCorrections(corRes.data);
      setAudits(audRes.data);
    } catch {
      addToast('Failed to load attendance records', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadLookups();
  }, []);

  useEffect(() => {
    loadRecords();
  }, [filters]);

  const handleReviewCorrection = async (id, status) => {
    try {
      await api.put(`/admin/attendance/corrections/${id}`, {
        status,
        reviewNotes: status === 'APPROVED' ? 'Approved by Admin' : 'Rejected by Admin',
      });
      addToast(`Correction request ${status.toLowerCase()}`);
      loadRecords();
    } catch {
      addToast('Failed to process correction', 'error');
    }
  };

  const presentCount = records.filter((r) => r.status === 'PRESENT' || r.status === 'LATE').length;
  const absentCount = records.filter((r) => r.status === 'ABSENT').length;

  const recordCols = [
    { header: 'Date', accessor: 'sessionDate', sortKey: 'sessionDate' },
    { header: 'Student ID', accessor: 'studentId', sortKey: 'studentId', render: (r) => <span className="font-mono font-bold text-blue-700">{r.studentId}</span> },
    { header: 'Student Name', accessor: 'studentName', sortKey: 'studentName' },
    { header: 'Subject', render: (r) => `${r.subjectCode} · ${r.subjectName}` },
    { header: 'Class', render: (r) => `${r.departmentCode} S${r.semesterNumber}-${r.sectionName}` },
    { header: 'Faculty', accessor: 'facultyName' },
    { header: 'Status', render: (r) => <StatusBadge status={r.status} /> },
    { header: 'Remarks', accessor: 'remarks' },
  ];

  const correctionCols = [
    { header: 'Student', render: (r) => `${r.studentId} — ${r.studentName}` },
    { header: 'Subject', accessor: 'subjectName' },
    { header: 'Date', accessor: 'sessionDate' },
    { header: 'Current', render: (r) => <StatusBadge status={r.currentStatus} /> },
    { header: 'Requested', render: (r) => <StatusBadge status={r.requestedStatus} /> },
    { header: 'Reason', accessor: 'reason' },
    { header: 'Status', render: (r) => <StatusBadge status={r.status} /> },
    {
      header: 'Actions',
      render: (r) =>
        r.status === 'PENDING' ? (
          <div className="flex gap-1.5">
            <Button size="sm" theme="faculty" onClick={() => handleReviewCorrection(r.id, 'APPROVED')}><Check className="h-3.5 w-3.5" /></Button>
            <Button size="sm" variant="danger" onClick={() => handleReviewCorrection(r.id, 'REJECTED')}><X className="h-3.5 w-3.5" /></Button>
          </div>
        ) : (
          <span className="text-xs text-slate-400">{r.reviewedByName || 'Reviewed'}</span>
        ),
    },
  ];

  const auditCols = [
    { header: 'Changed At', render: (r) => new Date(r.changedAt).toLocaleString() },
    { header: 'Student', render: (r) => `${r.studentId} — ${r.studentName}` },
    { header: 'Subject', accessor: 'subjectName' },
    { header: 'Old -> New', render: (r) => `${r.oldStatus || 'NEW'} -> ${r.newStatus}` },
    { header: 'Changed By', render: (r) => `${r.changedByName} (${r.changedByCode})` },
    { header: 'Reason', accessor: 'reason' },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="University Attendance Management"
        subtitle="Inspect daily, monthly, subject-wise, and student-wise records, correction requests, and audit history"
      />

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <StatCard title="Filtered Records" value={records.length} accent="navy" />
        <StatCard title="Present" value={presentCount} accent="emerald" />
        <StatCard title="Absent" value={absentCount} accent="red" />
      </div>

      <div className="flex flex-wrap gap-2">
        {[
          ['records', `All Attendance (${records.length})`],
          ['corrections', `Correction Requests (${corrections.filter((c) => c.status === 'PENDING').length} pending)`],
          ['audit', `Attendance Audit History (${audits.length})`],
        ].map(([k, label]) => (
          <button
            key={k}
            onClick={() => setTab(k)}
            className={`px-4 py-2 rounded-xl text-xs font-semibold ${
              tab === k ? 'bg-blue-700 text-white' : 'bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {tab === 'records' && (
        <>
          <Card className="p-4 grid grid-cols-1 sm:grid-cols-5 gap-3">
            <Select label="Department" value={filters.departmentId} onChange={(e) => setFilters({ ...filters, departmentId: e.target.value })}>
              <option value="">All Depts</option>
              {departments.map((d) => <option key={d.id} value={d.id}>{d.code}</option>)}
            </Select>
            <Select label="Subject" value={filters.subjectId} onChange={(e) => setFilters({ ...filters, subjectId: e.target.value })}>
              <option value="">All Subjects</option>
              {subjects.map((s) => <option key={s.id} value={s.id}>{s.subjectCode} — {s.name}</option>)}
            </Select>
            <Select label="Present / Absent" value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
              <option value="">All Status</option>
              <option value="PRESENT">Present Only</option>
              <option value="ABSENT">Absent Only</option>
            </Select>
            <Input label="From Date" type="date" value={filters.startDate} onChange={(e) => setFilters({ ...filters, startDate: e.target.value })} />
            <Input label="To Date" type="date" value={filters.endDate} onChange={(e) => setFilters({ ...filters, endDate: e.target.value })} />
          </Card>
          <DataTable columns={recordCols} data={records} loading={loading} />
        </>
      )}

      {tab === 'corrections' && <DataTable columns={correctionCols} data={corrections} loading={loading} />}
      {tab === 'audit' && <DataTable columns={auditCols} data={audits} loading={loading} />}
    </div>
  );
}
