import React, { useEffect, useState } from 'react';
import { Plus, Trash2 } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, Badge, PageHeader, Modal, Select, Input, StatusBadge } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { useToast } from '../../context/ToastContext';

export function FacultyAllocationPage() {
  const [allocations, setAllocations] = useState([]);
  const [faculty, setFaculty] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [semesters, setSemesters] = useState([]);
  const [sections, setSections] = useState([]);
  const [subjects, setSubjects] = useState([]);
  const [loading, setLoading] = useState(true);
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState({ facultyId: '', departmentId: '', semesterId: '', sectionId: '', subjectId: '' });
  const { addToast } = useToast();

  const loadAll = async () => {
    setLoading(true);
    try {
      const [a, f, d, sem, sec, sub] = await Promise.all([
        api.get('/faculty-assignments'),
        api.get('/admin/faculty?page=0&size=200'),
        api.get('/departments'),
        api.get('/semesters'),
        api.get('/sections'),
        api.get('/subjects'),
      ]);
      setAllocations(a.data);
      setFaculty(f.data.content || []);
      setDepartments(d.data);
      setSemesters(sem.data);
      setSections(sec.data);
      setSubjects(sub.data);
    } catch {
      addToast('Failed to load allocations', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleCreate = async (e) => {
    e.preventDefault();
    try {
      await api.post('/faculty-assignments', {
        facultyId: Number(form.facultyId),
        departmentId: Number(form.departmentId),
        semesterId: Number(form.semesterId),
        sectionId: Number(form.sectionId),
        subjectId: Number(form.subjectId),
      });
      addToast('Faculty allocated to class');
      setOpen(false);
      loadAll();
    } catch (err) {
      addToast(err.response?.data?.message || 'Allocation failed', 'error');
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Remove this faculty allocation?')) return;
    try {
      await api.delete(`/faculty-assignments/${id}`);
      addToast('Allocation removed');
      loadAll();
    } catch {
      addToast('Cannot remove allocation with existing sessions', 'error');
    }
  };

  const columns = [
    { header: 'Faculty ID', accessor: 'facultyCode', sortKey: 'facultyCode', render: (r) => <span className="font-mono font-bold text-blue-700">{r.facultyCode}</span> },
    { header: 'Faculty Name', accessor: 'facultyName', sortKey: 'facultyName' },
    { header: 'Department', accessor: 'departmentCode' },
    { header: 'Semester', render: (r) => `${r.semesterNumber}th Sem` },
    { header: 'Section', accessor: 'sectionName' },
    { header: 'Subject', render: (r) => `${r.subjectCode} — ${r.subjectName}` },
    { header: 'Academic Year', accessor: 'academicYearLabel' },
    { header: 'Actions', render: (r) => <Button size="sm" variant="danger" onClick={() => handleDelete(r.id)}><Trash2 className="h-3.5 w-3.5" /></Button> },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Faculty Subject & Section Allocation"
        subtitle="Assign faculty members to specific departments, semesters, sections, and subjects"
        actions={<Button theme="admin" onClick={() => setOpen(true)}><Plus className="h-4 w-4" /> Allocate Faculty</Button>}
      />
      <DataTable columns={columns} data={allocations} loading={loading} searchPlaceholder="Search allocations..." />
      <Modal open={open} onClose={() => setOpen(false)} title="Allocate Faculty to Class">
        <form onSubmit={handleCreate} className="space-y-4">
          <Select label="Faculty" required value={form.facultyId} onChange={(e) => setForm({ ...form, facultyId: e.target.value })}>
            <option value="">Select faculty</option>
            {faculty.map((f) => <option key={f.id} value={f.id}>{f.facultyId} — {f.fullName}</option>)}
          </Select>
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
            {sections.filter((s) => (!form.departmentId || s.departmentId === Number(form.departmentId)) && (!form.semesterId || s.semesterId === Number(form.semesterId)))
              .map((s) => <option key={s.id} value={s.id}>{s.departmentCode} S{s.semesterNumber} - Sec {s.name}</option>)}
          </Select>
          <Select label="Subject" required value={form.subjectId} onChange={(e) => setForm({ ...form, subjectId: e.target.value })}>
            <option value="">Select subject</option>
            {subjects.filter((s) => (!form.departmentId || s.departmentId === Number(form.departmentId)) && (!form.semesterId || s.semesterId === Number(form.semesterId)))
              .map((s) => <option key={s.id} value={s.id}>{s.subjectCode} — {s.name}</option>)}
          </Select>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setOpen(false)}>Cancel</Button>
            <Button type="submit" theme="admin">Save Allocation</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

export function StudentEnrollmentPage() {
  const [enrollments, setEnrollments] = useState([]);
  const [students, setStudents] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [semesters, setSemesters] = useState([]);
  const [sections, setSections] = useState([]);
  const [loading, setLoading] = useState(true);
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState({ studentDbId: '', departmentId: '', semesterId: '', sectionId: '', notes: '' });
  const { addToast } = useToast();

  const loadAll = async () => {
    setLoading(true);
    try {
      const [e, st, d, sem, sec] = await Promise.all([
        api.get('/student-enrollments'),
        api.get('/admin/students?page=0&size=200'),
        api.get('/departments'),
        api.get('/semesters'),
        api.get('/sections'),
      ]);
      setEnrollments(e.data);
      setStudents(st.data.content || []);
      setDepartments(d.data);
      setSemesters(sem.data);
      setSections(sec.data);
    } catch {
      addToast('Failed to load enrollments', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleEnroll = async (e) => {
    e.preventDefault();
    try {
      await api.post('/student-enrollments', {
        studentDbId: Number(form.studentDbId),
        departmentId: Number(form.departmentId),
        semesterId: Number(form.semesterId),
        sectionId: Number(form.sectionId),
        notes: form.notes,
      });
      addToast('Student enrollment saved');
      setOpen(false);
      loadAll();
    } catch (err) {
      addToast(err.response?.data?.message || 'Enrollment failed', 'error');
    }
  };

  const columns = [
    { header: 'Student ID', accessor: 'studentId', sortKey: 'studentId', render: (r) => <span className="font-mono font-bold text-blue-700">{r.studentId}</span> },
    { header: 'Student Name', accessor: 'studentName', sortKey: 'studentName' },
    { header: 'Department', accessor: 'departmentCode' },
    { header: 'Semester', render: (r) => `Sem ${r.semesterNumber}` },
    { header: 'Section', accessor: 'sectionName' },
    { header: 'Academic Year', accessor: 'academicYearLabel' },
    { header: 'Status', render: (r) => <Badge variant={r.status === 'ACTIVE' ? 'emerald' : 'neutral'}>{r.status}</Badge> },
    { header: 'Notes', accessor: 'notes' },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Student Enrollment & History"
        subtitle="Manage student section enrollments, transfers, semester promotions, and historical records"
        actions={<Button theme="admin" onClick={() => setOpen(true)}><Plus className="h-4 w-4" /> New Enrollment</Button>}
      />
      <DataTable columns={columns} data={enrollments} loading={loading} searchPlaceholder="Search enrollment history..." />
      <Modal open={open} onClose={() => setOpen(false)} title="Enroll / Update Student Placement">
        <form onSubmit={handleEnroll} className="space-y-4">
          <Select label="Student" required value={form.studentDbId} onChange={(e) => setForm({ ...form, studentDbId: e.target.value })}>
            <option value="">Select student</option>
            {students.map((s) => <option key={s.id} value={s.id}>{s.studentId} — {s.fullName}</option>)}
          </Select>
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
            {sections.map((s) => <option key={s.id} value={s.id}>{s.departmentCode} S{s.semesterNumber} - Sec {s.name}</option>)}
          </Select>
          <Input label="Notes" value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setOpen(false)}>Cancel</Button>
            <Button type="submit" theme="admin">Save Enrollment</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
