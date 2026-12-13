import React, { useEffect, useRef, useState } from 'react';
import { Plus, Upload, Download, Eye, Edit2, UserCheck, UserX, ArrowUpRight, RefreshCw } from 'lucide-react';
import api, { downloadFile } from '../../api/client';
import { Card, Button, StatusBadge, PageHeader, Modal, Input, Select } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { AccountResultModal, EmailDeliveryBadge } from '../../components/admin/AccountResultModal';
import { useInstitution } from '../../context/InstitutionContext';
import { useToast } from '../../context/ToastContext';

export function StudentsPage({ initialAction = null }) {
  const [students, setStudents] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [semesters, setSemesters] = useState([]);
  const [sections, setSections] = useState([]);
  const [filters, setFilters] = useState({ departmentId: '', semesterId: '', sectionId: '' });
  const [loading, setLoading] = useState(true);

  const [formOpen, setFormOpen] = useState(false);
  const [editStudent, setEditStudent] = useState(null);
  const [viewStudent, setViewStudent] = useState(null);
  const [resultStudent, setResultStudent] = useState(null);
  const [confirmDeactivate, setConfirmDeactivate] = useState(null);
  const [promoteModal, setPromoteModal] = useState(null);
  const [promoteForm, setPromoteForm] = useState({ targetSemesterId: '', targetSectionId: '', notes: '' });
  const [form, setForm] = useState({
    fullName: '', email: '', mobileNumber: '', gender: 'MALE', dateOfBirth: '2005-05-15',
    admissionYear: 2025, departmentId: '', semesterId: '', sectionId: '', address: '',
  });
  const [saving, setSaving] = useState(false);
  const [resendingId, setResendingId] = useState(null);
  const fileRef = useRef(null);
  const { subdomain } = useInstitution();
  const { addToast } = useToast();

  const loadLookups = async () => {
    const [d, sem, sec] = await Promise.all([api.get('/departments'), api.get('/semesters'), api.get('/sections')]);
    setDepartments(d.data);
    setSemesters(sem.data);
    setSections(sec.data);
  };

  const loadStudents = async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({ page: '0', size: '200' });
      if (filters.departmentId) params.append('departmentId', filters.departmentId);
      if (filters.semesterId) params.append('semesterId', filters.semesterId);
      if (filters.sectionId) params.append('sectionId', filters.sectionId);
      const res = await api.get(`/admin/students?${params.toString()}`);
      setStudents(res.data.content || []);
    } catch {
      addToast('Failed to load students', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadLookups();
  }, []);

  useEffect(() => {
    if (initialAction === 'add' && departments.length > 0 && !formOpen) {
      openCreate();
    }
  }, [initialAction, departments.length]);

  useEffect(() => {
    loadStudents();
  }, [filters]);

  const openCreate = () => {
    setEditStudent(null);
    setForm({
      fullName: '', email: '', mobileNumber: '', gender: 'MALE', dateOfBirth: '2005-05-15',
      admissionYear: new Date().getFullYear(),
      departmentId: departments[0]?.id || '',
      semesterId: semesters[0]?.id || '',
      sectionId: sections[0]?.id || '',
      address: '',
    });
    setFormOpen(true);
  };

  const openEdit = (s) => {
    setEditStudent(s);
    setForm({
      fullName: s.fullName, email: s.email, mobileNumber: s.mobileNumber, gender: s.gender,
      dateOfBirth: s.dateOfBirth || '', admissionYear: s.admissionYear,
      departmentId: s.departmentId, semesterId: s.semesterId, sectionId: s.sectionId, address: s.address || '',
    });
    setFormOpen(true);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      const payload = {
        ...form,
        admissionYear: Number(form.admissionYear),
        departmentId: Number(form.departmentId),
        semesterId: Number(form.semesterId),
        sectionId: Number(form.sectionId),
        institutionSubdomain: subdomain || undefined,
      };
      if (editStudent) {
        await api.put(`/admin/students/${editStudent.id}`, payload);
        addToast('Student updated');
        setFormOpen(false);
      } else {
        const res = await api.post('/admin/students', payload);
        setFormOpen(false);
        setResultStudent(res.data);
        if (res.data.emailDeliveryStatus === 'SENT') {
          addToast(`Created ${res.data.studentId} and sent credentials email.`);
        } else {
          addToast(`Created ${res.data.studentId}, but email delivery failed.`, 'error');
        }
      }
      loadStudents();
    } catch (err) {
      addToast(err.response?.data?.message || 'Failed to save student', 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleResendCredentials = async (s) => {
    setResendingId(s.id);
    try {
      const res = await api.post(`/admin/students/${s.id}/resend-credentials`);
      if (resultStudent?.id === s.id) setResultStudent(res.data);
      if (viewStudent?.id === s.id) setViewStudent(res.data);
      if (res.data.emailDeliveryStatus === 'SENT') {
        addToast(`New 24h temporary password emailed to ${res.data.email}`);
      } else {
        addToast(`Credentials regenerated, but SMTP failed: ${res.data.emailDeliveryError}`, 'error');
      }
      loadStudents();
    } catch (err) {
      addToast(err.response?.data?.message || 'Failed to resend credentials', 'error');
    } finally {
      setResendingId(null);
    }
  };

  const applyStatusChange = async (s, nextStatus) => {
    try {
      const res = await api.patch(`/admin/students/${s.id}/status?status=${nextStatus}`);
      addToast(`Account status changed to ${nextStatus}`);
      if (resultStudent?.id === s.id) setResultStudent(res.data);
      if (viewStudent?.id === s.id) setViewStudent(res.data);
      setConfirmDeactivate(null);
      loadStudents();
    } catch {
      addToast('Failed to update status', 'error');
    }
  };

  const handleExcelImport = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const fd = new FormData();
    fd.append('file', file);
    try {
      const res = await api.post('/admin/students/import', fd, { headers: { 'Content-Type': 'multipart/form-data' } });
      addToast(`Imported ${res.data.importedCount} students`);
      loadStudents();
    } catch (err) {
      addToast(err.response?.data?.message || 'Excel import failed', 'error');
    }
    e.target.value = '';
  };

  const handlePromote = async (e) => {
    e.preventDefault();
    try {
      await api.post(`/admin/students/${promoteModal.id}/promote`, {
        targetSemesterId: Number(promoteForm.targetSemesterId),
        targetSectionId: Number(promoteForm.targetSectionId),
        notes: promoteForm.notes,
      });
      addToast('Student promoted successfully');
      setPromoteModal(null);
      loadStudents();
    } catch (err) {
      addToast(err.response?.data?.message || 'Promotion failed', 'error');
    }
  };

  const columns = [
    { header: 'Student ID', accessor: 'studentId', sortKey: 'studentId', render: (r) => <span className="font-mono font-bold text-blue-700 dark:text-blue-400">{r.studentId}</span> },
    { header: 'Name', accessor: 'fullName', sortKey: 'fullName' },
    { header: 'Email', accessor: 'email' },
    { header: 'Mobile', accessor: 'mobileNumber' },
    { header: 'Department', accessor: 'departmentCode', sortKey: 'departmentCode' },
    { header: 'Sem / Sec', render: (r) => `Sem ${r.semesterNumber} · Sec ${r.sectionName}` },
    { header: 'Email Delivery', render: (r) => <EmailDeliveryBadge status={r.emailDeliveryStatus} /> },
    { header: 'Status', render: (r) => <StatusBadge status={r.accountStatus} /> },
    {
      header: 'Actions',
      render: (r) => (
        <div className="flex items-center gap-1.5">
          <Button size="sm" variant="secondary" title="View Details" onClick={() => setViewStudent(r)}><Eye className="h-3.5 w-3.5" /></Button>
          <Button size="sm" variant="secondary" title="Resend Temporary Password" loading={resendingId === r.id} onClick={() => handleResendCredentials(r)}><RefreshCw className="h-3.5 w-3.5" /></Button>
          <Button size="sm" variant="secondary" title="Edit" onClick={() => openEdit(r)}><Edit2 className="h-3.5 w-3.5" /></Button>
          <Button size="sm" variant="secondary" title="Promote / Transfer" onClick={() => {
            setPromoteModal(r);
            setPromoteForm({ targetSemesterId: r.semesterId, targetSectionId: r.sectionId, notes: '' });
          }}><ArrowUpRight className="h-3.5 w-3.5" /></Button>
          {r.accountStatus === 'ACTIVE' ? (
            <Button size="sm" variant="danger" title="Deactivate" onClick={() => setConfirmDeactivate(r)}>
              <UserX className="h-3.5 w-3.5" />
            </Button>
          ) : (
            <Button size="sm" variant="secondary" title="Activate" onClick={() => applyStatusChange(r, 'ACTIVE')}>
              <UserCheck className="h-3.5 w-3.5" />
            </Button>
          )}
        </div>
      ),
    },
  ];

  const availableSections = sections.filter(
    (sec) => (!form.departmentId || sec.departmentId === Number(form.departmentId)) &&
             (!form.semesterId || sec.semesterId === Number(form.semesterId))
  );

  const selectedDepartment = departments.find((d) => String(d.id) === String(form.departmentId));
  const idYearSuffix = String(Math.abs(Number(form.admissionYear || new Date().getFullYear())) % 100).padStart(2, '0');
  const idDeptLetters = (selectedDepartment?.code || 'DEPT').toUpperCase().replace(/[^A-Z]/g, '') || 'DEPT';
  const studentIdPreview = `KUB${idYearSuffix}${idDeptLetters}001`;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Student Management"
        subtitle="Create student records, issue unique sequential IDs, and dispatch secure temporary credentials"
        actions={
          <>
            <input ref={fileRef} type="file" accept=".xlsx,.xls" onChange={handleExcelImport} className="hidden" />
            <Button variant="secondary" onClick={() => fileRef.current?.click()}><Upload className="h-4 w-4" /> Import Excel</Button>
            <Button variant="secondary" onClick={() => downloadFile('/admin/students/export', 'smartattend-students.xlsx')}><Download className="h-4 w-4" /> Export Excel</Button>
            <Button theme="admin" onClick={openCreate}><Plus className="h-4 w-4" /> Add Student</Button>
          </>
        }
      />

      {initialAction === 'import' && (
        <Card className="p-5 border-blue-200 bg-blue-50/60 dark:bg-blue-950/30 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="space-y-1">
            <h3 className="text-sm font-bold text-blue-900 dark:text-blue-200">Bulk Import Students via Excel (.xlsx)</h3>
            <p className="text-xs text-blue-800/80 dark:text-blue-300">
              Columns (Row 1 header, data from Row 2): Full Name, Email, Mobile, Gender, Admission Year, Dept Code, Semester (1-8), Section, Address.
            </p>
          </div>
          <Button theme="admin" onClick={() => fileRef.current?.click()}>
            <Upload className="h-4 w-4" /> Upload .xlsx File
          </Button>
        </Card>
      )}

      <Card className="p-4">
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <Select label="Filter Department" value={filters.departmentId} onChange={(e) => setFilters({ ...filters, departmentId: e.target.value })}>
            <option value="">All Departments</option>
            {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
          </Select>
          <Select label="Filter Semester" value={filters.semesterId} onChange={(e) => setFilters({ ...filters, semesterId: e.target.value })}>
            <option value="">All Semesters</option>
            {semesters.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </Select>
          <Select label="Filter Section" value={filters.sectionId} onChange={(e) => setFilters({ ...filters, sectionId: e.target.value })}>
            <option value="">All Sections</option>
            {sections.map((s) => <option key={s.id} value={s.id}>{s.departmentCode} S{s.semesterNumber}-{s.name}</option>)}
          </Select>
        </div>
      </Card>

      <DataTable
        columns={columns}
        data={students}
        loading={loading}
        searchPlaceholder="Search by Student ID, name, email, or mobile..."
        emptyTitle="No students created yet"
        emptyDescription="Add departments, semesters, and sections first, then click Add Student to generate a Registration ID and email credentials."
      />

      {/* Create/Edit Modal */}
      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={editStudent ? `Edit Student (${editStudent.studentId})` : 'Add New Student'}
        subtitle={editStudent ? 'Update academic and contact details' : 'Unique Registration ID and 24h temporary password will be generated on backend'}
        size="lg"
      >
        <form onSubmit={handleSave} className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          {!editStudent && (
            <div className="sm:col-span-2 rounded-xl border border-blue-200 bg-blue-50/70 dark:border-blue-800 dark:bg-blue-950/40 px-4 py-2.5 flex flex-wrap items-center justify-between gap-2 text-xs">
              <span className="text-blue-900 dark:text-blue-200 font-medium">
                Registration ID Sequence Preview (based on Admission Year &amp; Department):
              </span>
              <code className="font-mono font-bold text-blue-700 dark:text-blue-300 text-sm">
                {studentIdPreview} …
              </code>
            </div>
          )}
          <Input label="Full Name" required value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} />
          <Input label="Email Address" type="email" required disabled={Boolean(editStudent)} value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
          <Input label="Mobile Number" required value={form.mobileNumber} onChange={(e) => setForm({ ...form, mobileNumber: e.target.value })} />
          <Select label="Gender" value={form.gender} onChange={(e) => setForm({ ...form, gender: e.target.value })}>
            <option value="MALE">Male</option>
            <option value="FEMALE">Female</option>
            <option value="OTHER">Other</option>
          </Select>
          <Input label="Date of Birth" type="date" value={form.dateOfBirth} onChange={(e) => setForm({ ...form, dateOfBirth: e.target.value })} />
          <Input label="Admission Year" type="number" required disabled={Boolean(editStudent)} value={form.admissionYear} onChange={(e) => setForm({ ...form, admissionYear: e.target.value })} />
          <Select label="Department" required value={form.departmentId} onChange={(e) => setForm({ ...form, departmentId: e.target.value })}>
            <option value="">Select department</option>
            {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
          </Select>
          <Select label="Semester" required value={form.semesterId} onChange={(e) => setForm({ ...form, semesterId: e.target.value })}>
            <option value="">Select semester</option>
            {semesters.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </Select>
          <Select label="Section" required value={form.sectionId} onChange={(e) => setForm({ ...form, sectionId: e.target.value })}>
            <option value="">Select section</option>
            {(availableSections.length ? availableSections : sections).map((s) => (
              <option key={s.id} value={s.id}>{s.departmentCode} · S{s.semesterNumber} · Sec {s.name}</option>
            ))}
          </Select>
          <Input label="Address" value={form.address} onChange={(e) => setForm({ ...form, address: e.target.value })} />
          <div className="sm:col-span-2 flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setFormOpen(false)}>Cancel</Button>
            <Button type="submit" theme="admin" loading={saving}>{editStudent ? 'Save Changes' : 'Create Student & Email Credentials'}</Button>
          </div>
        </form>
      </Modal>

      {/* Account Created Result / Credential Actions Modal */}
      <AccountResultModal
        account={resultStudent}
        roleLabel="Student"
        codeValue={resultStudent?.studentId}
        onClose={() => setResultStudent(null)}
        onResend={() => handleResendCredentials(resultStudent)}
        onActivate={() => applyStatusChange(resultStudent, 'ACTIVE')}
        onRequestDeactivate={() => setConfirmDeactivate(resultStudent)}
        resending={resendingId === resultStudent?.id}
      />

      {/* View Profile Modal */}
      <Modal open={Boolean(viewStudent)} onClose={() => setViewStudent(null)} title={viewStudent?.fullName || 'Student Profile'} subtitle={viewStudent?.studentId}>
        {viewStudent && (
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3 text-sm">
              <div><span className="text-xs text-slate-400 block">Email</span><strong>{viewStudent.email}</strong></div>
              <div><span className="text-xs text-slate-400 block">Mobile</span><strong>{viewStudent.mobileNumber}</strong></div>
              <div><span className="text-xs text-slate-400 block">Department</span><strong>{viewStudent.departmentName}</strong></div>
              <div><span className="text-xs text-slate-400 block">Semester & Section</span><strong>Sem {viewStudent.semesterNumber} · Sec {viewStudent.sectionName}</strong></div>
              <div><span className="text-xs text-slate-400 block">Admission Year</span><strong>{viewStudent.admissionYear}</strong></div>
              <div><span className="text-xs text-slate-400 block">Overall Attendance</span><strong>{viewStudent.attendancePercentage}%</strong></div>
              <div><span className="text-xs text-slate-400 block">Account Status</span><div className="mt-1"><StatusBadge status={viewStudent.accountStatus} /></div></div>
              <div><span className="text-xs text-slate-400 block">Email Delivery</span><div className="mt-1"><EmailDeliveryBadge status={viewStudent.emailDeliveryStatus} /></div></div>
              <div className="col-span-2"><span className="text-xs text-slate-400 block">Address</span><strong>{viewStudent.address || 'N/A'}</strong></div>
            </div>
            <div className="flex flex-wrap justify-end gap-2 pt-3 border-t border-slate-100 dark:border-slate-800">
              <Button size="sm" variant="secondary" loading={resendingId === viewStudent.id} onClick={() => handleResendCredentials(viewStudent)}>
                <RefreshCw className="h-3.5 w-3.5" /> Resend Temporary Password
              </Button>
              {viewStudent.accountStatus === 'ACTIVE' ? (
                <Button size="sm" variant="danger" onClick={() => setConfirmDeactivate(viewStudent)}>
                  <UserX className="h-3.5 w-3.5" /> Deactivate Account
                </Button>
              ) : (
                <Button size="sm" theme="faculty" onClick={() => applyStatusChange(viewStudent, 'ACTIVE')}>
                  <UserCheck className="h-3.5 w-3.5" /> Activate Account
                </Button>
              )}
            </div>
          </div>
        )}
      </Modal>

      {/* Deactivate Confirmation Modal */}
      <Modal
        open={Boolean(confirmDeactivate)}
        onClose={() => setConfirmDeactivate(null)}
        title="Confirm Account Deactivation"
        subtitle={confirmDeactivate ? `${confirmDeactivate.fullName} (${confirmDeactivate.studentId})` : ''}
        size="sm"
      >
        <div className="space-y-4">
          <p className="text-sm text-slate-600 dark:text-slate-300">
            Are you sure you want to deactivate this student account? They will immediately lose portal sign-in access until reactivated by an Administrator.
          </p>
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setConfirmDeactivate(null)}>Cancel</Button>
            <Button variant="danger" onClick={() => applyStatusChange(confirmDeactivate, 'INACTIVE')}>Confirm Deactivate</Button>
          </div>
        </div>
      </Modal>

      {/* Promote / Transfer Modal */}
      <Modal open={Boolean(promoteModal)} onClose={() => setPromoteModal(null)} title="Promote Semester / Transfer Section" subtitle={promoteModal ? `${promoteModal.fullName} (${promoteModal.studentId})` : ''}>
        <form onSubmit={handlePromote} className="space-y-4">
          <Select label="Target Semester" required value={promoteForm.targetSemesterId} onChange={(e) => setPromoteForm({ ...promoteForm, targetSemesterId: e.target.value })}>
            {semesters.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </Select>
          <Select label="Target Section" required value={promoteForm.targetSectionId} onChange={(e) => setPromoteForm({ ...promoteForm, targetSectionId: e.target.value })}>
            {sections.map((s) => <option key={s.id} value={s.id}>{s.departmentCode} · S{s.semesterNumber} · Sec {s.name}</option>)}
          </Select>
          <Input label="Remarks / Notes" value={promoteForm.notes} onChange={(e) => setPromoteForm({ ...promoteForm, notes: e.target.value })} />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setPromoteModal(null)}>Cancel</Button>
            <Button type="submit" theme="admin">Save Enrollment Change</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
