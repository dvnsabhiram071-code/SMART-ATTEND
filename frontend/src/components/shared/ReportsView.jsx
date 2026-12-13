import React, { useEffect, useState } from 'react';
import { Download, FileSpreadsheet, FileText, Filter } from 'lucide-react';
import api, { downloadFile } from '../../api/client';
import { Card, Button, PageHeader, Select, Input, StatusBadge, StatCard } from '../ui/UI';
import { DataTable } from '../ui/DataTable';
import { useToast } from '../../context/ToastContext';

export function ReportsView({ roleTheme = 'admin', allowedTypes }) {
  const defaultTypes = allowedTypes || [
    { value: 'DAILY', label: 'Daily Report' },
    { value: 'WEEKLY', label: 'Weekly Report' },
    { value: 'MONTHLY', label: 'Monthly Report' },
    { value: 'STUDENT', label: 'Student-wise Report' },
    { value: 'FACULTY', label: 'Faculty-wise Report' },
    { value: 'SUBJECT', label: 'Subject-wise Report' },
    { value: 'SECTION', label: 'Section-wise Report' },
    { value: 'DEPARTMENT', label: 'Department-wise Report' },
    { value: 'LOW_ATTENDANCE', label: 'Low Attendance Report (<75%)' },
  ];

  const [type, setType] = useState(defaultTypes[0].value);
  const [date, setDate] = useState(new Date().toISOString().slice(0, 10));
  const [departmentId, setDepartmentId] = useState('');
  const [departments, setDepartments] = useState([]);
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const { addToast } = useToast();

  useEffect(() => {
    api.get('/departments').then((r) => setDepartments(r.data)).catch(() => {});
  }, []);

  const loadReport = async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({ type });
      if (type === 'DAILY' || type === 'WEEKLY') params.append('date', date);
      if (departmentId) params.append('departmentId', departmentId);
      const res = await api.get(`/reports/generate?${params.toString()}`);
      setReport(res.data);
    } catch {
      addToast('Failed to generate report', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadReport();
  }, [type, date, departmentId]);

  const handleDownload = async (format) => {
    try {
      const params = new URLSearchParams({ type });
      if (type === 'DAILY' || type === 'WEEKLY') params.append('date', date);
      if (departmentId) params.append('departmentId', departmentId);
      const ext = format === 'pdf' ? 'pdf' : 'xlsx';
      await downloadFile(`/reports/export/${format}?${params.toString()}`, `smartattend-${type.toLowerCase()}.${ext}`);
      addToast(`${format.toUpperCase()} report downloaded`);
    } catch {
      addToast(`Failed to download ${format.toUpperCase()}`, 'error');
    }
  };

  const columns = [
    { header: 'Code / Date', accessor: 'primaryCode', sortKey: 'primaryCode' },
    { header: 'Name / Subject', accessor: 'primaryName', sortKey: 'primaryName' },
    { header: 'Context', accessor: 'secondaryInfo' },
    { header: 'Present', accessor: 'present', sortKey: 'present' },
    { header: 'Absent', accessor: 'absent', sortKey: 'absent' },
    { header: 'Total', accessor: 'total', sortKey: 'total' },
    { header: 'Percentage', accessor: 'percentage', sortKey: 'percentage', render: (r) => <span className="font-bold">{r.percentage}%</span> },
    { header: 'Status', accessor: 'status', render: (r) => <StatusBadge status={r.status} /> },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Attendance Reports & Exports"
        subtitle="Generate official Kishkinda University attendance summaries in PDF and Excel formats"
        actions={
          <>
            <Button variant="secondary" onClick={() => handleDownload('pdf')}>
              <FileText className="h-4 w-4 text-red-600" /> Download PDF
            </Button>
            {roleTheme !== 'student' && (
              <Button theme={roleTheme} onClick={() => handleDownload('excel')}>
                <FileSpreadsheet className="h-4 w-4" /> Download Excel
              </Button>
            )}
          </>
        }
      />

      <Card className="p-4">
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 items-end">
          <Select label="Report Type" value={type} onChange={(e) => setType(e.target.value)}>
            {defaultTypes.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
          </Select>
          {(type === 'DAILY' || type === 'WEEKLY') && (
            <Input label="Reference Date" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
          )}
          {roleTheme === 'admin' && (
            <Select label="Department Filter" value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}>
              <option value="">All Departments</option>
              {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
            </Select>
          )}
        </div>
      </Card>

      {report && (
        <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
          <StatCard title="Total Records" value={report.totalRecords} accent="navy" />
          <StatCard title="Total Present" value={report.presentCount} accent="emerald" />
          <StatCard title="Total Absent" value={report.absentCount} accent="red" />
          <StatCard title="Average Attendance" value={`${report.averagePercentage}%`} accent={roleTheme === 'faculty' ? 'emerald' : roleTheme === 'student' ? 'violet' : 'blue'} />
        </div>
      )}

      <DataTable
        columns={columns}
        data={report?.rows || []}
        loading={loading}
        searchPlaceholder="Search report rows..."
      />
    </div>
  );
}
