import React, { useEffect, useState } from 'react';
import { AlertTriangle, MessageSquarePlus } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, Badge, StatusBadge, PageHeader, Modal, Select, Input } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { TimetableGrid } from '../../components/shared/TimetableGrid';
import { useToast } from '../../context/ToastContext';

export function StudentTimetablePage() {
  const [slots, setSlots] = useState([]);
  useEffect(() => { api.get('/student/timetable').then((r) => setSlots(r.data)); }, []);
  return (
    <div className="space-y-6">
      <PageHeader title="My Weekly Timetable" subtitle="Class timings, assigned faculty, and rooms for your section" />
      <TimetableGrid slots={slots} showSection={false} />
    </div>
  );
}

export function StudentHistoryPage() {
  const [records, setRecords] = useState([]);
  const [loading, setLoading] = useState(true);
  const [reqRow, setReqRow] = useState(null);
  const [requestedStatus, setRequestedStatus] = useState('PRESENT');
  const [reason, setReason] = useState('');
  const { addToast } = useToast();

  useEffect(() => {
    api.get('/student/attendance').then((r) => setRecords(r.data)).finally(() => setLoading(false));
  }, []);

  const submitCorrection = async (e) => {
    e.preventDefault();
    try {
      await api.post('/attendance/corrections', {
        attendanceId: reqRow.id,
        requestedStatus,
        reason,
      });
      addToast('Correction request submitted to Admin for review');
      setReqRow(null);
      setReason('');
    } catch (err) {
      addToast(err.response?.data?.message || 'Submission failed', 'error');
    }
  };

  const columns = [
    { header: 'Date', accessor: 'sessionDate', sortKey: 'sessionDate' },
    { header: 'Subject', render: (r) => `${r.subjectCode} · ${r.subjectName}` },
    { header: 'Topic', accessor: 'topic' },
    { header: 'Faculty', accessor: 'facultyName' },
    { header: 'Status', render: (r) => <StatusBadge status={r.status} /> },
    {
      header: 'Action',
      render: (r) => r.status === 'ABSENT' ? (
        <Button size="sm" variant="secondary" onClick={() => { setReqRow(r); setRequestedStatus('EXCUSED'); }}>
          <MessageSquarePlus className="h-3.5 w-3.5" /> Request Correction
        </Button>
      ) : null,
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader title="My Attendance History" subtitle="Complete date-wise and subject-wise attendance log" />
      <DataTable columns={columns} data={records} loading={loading} searchPlaceholder="Search by subject or date..." />

      <Modal open={Boolean(reqRow)} onClose={() => setReqRow(null)} title="Request Attendance Correction" subtitle={reqRow ? `${reqRow.subjectName} (${reqRow.sessionDate})` : ''}>
        <form onSubmit={submitCorrection} className="space-y-4">
          <Select label="Requested Status" value={requestedStatus} onChange={(e) => setRequestedStatus(e.target.value)}>
            <option value="PRESENT">Present (Marking Error)</option>
            <option value="EXCUSED">Excused (Medical / Official Duty)</option>
          </Select>
          <Input label="Explanation / Proof Reference" required value={reason} onChange={(e) => setReason(e.target.value)} />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setReqRow(null)}>Cancel</Button>
            <Button type="submit" theme="student">Submit Request</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

export function StudentAlertsPage() {
  const [data, setData] = useState(null);
  useEffect(() => { api.get('/student/dashboard').then((r) => setData(r.data)); }, []);
  if (!data) return null;

  const lowSubs = data.subjectSummaries.filter((s) => s.belowThreshold);

  return (
    <div className="space-y-6">
      <PageHeader title="Low Attendance Alerts" subtitle={`Subjects and overall attendance monitored against the ${data.threshold}% minimum`} />
      <Card className="p-6 space-y-3">
        <div className="flex items-center justify-between">
          <h3 className="font-display font-bold text-base">Overall Standing</h3>
          <Badge variant={data.belowThreshold ? 'red' : 'emerald'}>{data.overallPercentage}%</Badge>
        </div>
        <p className="text-sm text-slate-600 dark:text-slate-300">
          {data.belowThreshold
            ? `Your overall attendance is below ${data.threshold}%. Attend the next ${data.classesNeededFor75} consecutive classes without absence to recover.`
            : `Great job! Your overall attendance meets the ${data.threshold}% university requirement.`}
        </p>
      </Card>

      <div className="space-y-3">
        <h3 className="font-display font-bold text-sm">Subject-wise Warnings ({lowSubs.length})</h3>
        {lowSubs.length === 0 ? (
          <Card className="p-6 text-sm text-emerald-700 font-medium">No subject-wise attendance shortages detected.</Card>
        ) : (
          lowSubs.map((s) => (
            <Card key={s.subjectId} className="p-5 border-l-4 border-l-red-500 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div className="flex items-start gap-3">
                <AlertTriangle className="h-5 w-5 text-red-600 shrink-0 mt-0.5" />
                <div>
                  <h4 className="font-bold text-sm">{s.subjectName} ({s.subjectCode})</h4>
                  <p className="text-xs text-slate-500">Present {s.present} of {s.total} classes · Need {s.classesNeededFor75} more consecutive classes for 75%</p>
                </div>
              </div>
              <Badge variant="red">{s.percentage}%</Badge>
            </Card>
          ))
        )}
      </div>
    </div>
  );
}
