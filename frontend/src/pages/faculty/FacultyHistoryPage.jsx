import React, { useEffect, useState } from 'react';
import { Edit2 } from 'lucide-react';
import api from '../../api/client';
import { Button, StatusBadge, PageHeader, Modal, Select, Input } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { useToast } from '../../context/ToastContext';

export function FacultyHistoryPage() {
  const [records, setRecords] = useState([]);
  const [loading, setLoading] = useState(true);
  const [editRow, setEditRow] = useState(null);
  const [status, setStatus] = useState('PRESENT');
  const [reason, setReason] = useState('');
  const [saving, setSaving] = useState(false);
  const { addToast } = useToast();

  const load = async () => {
    setLoading(true);
    try {
      const res = await api.get('/faculty/attendance-history');
      setRecords(res.data);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleUpdate = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      await api.put(`/attendance/${editRow.id}`, { status, reason });
      addToast('Attendance updated and logged to audit trail');
      setEditRow(null);
      setReason('');
      load();
    } catch (err) {
      addToast(err.response?.data?.message || 'Update failed', 'error');
    } finally {
      setSaving(false);
    }
  };

  const columns = [
    { header: 'Date', accessor: 'sessionDate', sortKey: 'sessionDate' },
    { header: 'Subject', render: (r) => `${r.subjectCode} · ${r.subjectName}` },
    { header: 'Section', render: (r) => `${r.departmentCode} S${r.semesterNumber}-${r.sectionName}` },
    { header: 'Student ID', accessor: 'studentId', render: (r) => <span className="font-mono font-bold text-emerald-700">{r.studentId}</span> },
    { header: 'Student Name', accessor: 'studentName' },
    { header: 'Status', render: (r) => <StatusBadge status={r.status} /> },
    {
      header: 'Edit',
      render: (r) => (
        <Button size="sm" variant="secondary" onClick={() => { setEditRow(r); setStatus(r.status); setReason(''); }}>
          <Edit2 className="h-3.5 w-3.5" /> Edit
        </Button>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader title="Attendance History & Revisions" subtitle="Review marked sessions and update records with mandatory audit reasons" />
      <DataTable columns={columns} data={records} loading={loading} searchPlaceholder="Filter by student, subject, or date..." />

      <Modal open={Boolean(editRow)} onClose={() => setEditRow(null)} title="Edit Attendance Record" subtitle={editRow ? `${editRow.studentId} — ${editRow.subjectName} (${editRow.sessionDate})` : ''}>
        <form onSubmit={handleUpdate} className="space-y-4">
          <Select label="Updated Status" value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="PRESENT">Present</option>
            <option value="ABSENT">Absent</option>
            <option value="LATE">Late</option>
            <option value="EXCUSED">Excused</option>
          </Select>
          <Input label="Audit Reason (Mandatory)" required placeholder="e.g. Medical certificate verified" value={reason} onChange={(e) => setReason(e.target.value)} />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setEditRow(null)}>Cancel</Button>
            <Button type="submit" theme="faculty" loading={saving}>Update & Log Audit</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
