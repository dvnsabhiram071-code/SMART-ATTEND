import React, { useEffect, useState } from 'react';
import { Plus, Trash2, Edit2 } from 'lucide-react';
import api from '../../api/client';
import { Button, PageHeader, Modal, Select, Input } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { TimetableGrid } from '../../components/shared/TimetableGrid';
import { useToast } from '../../context/ToastContext';

export function AdminTimetablePage() {
  const [slots, setSlots] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [semesters, setSemesters] = useState([]);
  const [sections, setSections] = useState([]);
  const [subjects, setSubjects] = useState([]);
  const [faculty, setFaculty] = useState([]);
  const [view, setView] = useState('grid');
  const [open, setOpen] = useState(false);
  const [editId, setEditId] = useState(null);
  const [form, setForm] = useState({
    departmentId: '', semesterId: '', sectionId: '', subjectId: '', facultyId: '',
    dayOfWeek: 'MONDAY', startTime: '09:00', endTime: '10:00', classroom: 'CS-201',
  });
  const [loading, setLoading] = useState(true);
  const { addToast } = useToast();

  const loadAll = async () => {
    setLoading(true);
    try {
      const [t, d, sem, sec, sub, fac] = await Promise.all([
        api.get('/timetables'),
        api.get('/departments'),
        api.get('/semesters'),
        api.get('/sections'),
        api.get('/subjects'),
        api.get('/admin/faculty?page=0&size=200'),
      ]);
      setSlots(t.data);
      setDepartments(d.data);
      setSemesters(sem.data);
      setSections(sec.data);
      setSubjects(sub.data);
      setFaculty(fac.data.content || []);
    } catch {
      addToast('Failed to load timetables', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleSave = async (e) => {
    e.preventDefault();
    try {
      const payload = {
        departmentId: Number(form.departmentId),
        semesterId: Number(form.semesterId),
        sectionId: Number(form.sectionId),
        subjectId: Number(form.subjectId),
        facultyId: Number(form.facultyId),
        dayOfWeek: form.dayOfWeek,
        startTime: form.startTime.length === 5 ? `${form.startTime}:00` : form.startTime,
        endTime: form.endTime.length === 5 ? `${form.endTime}:00` : form.endTime,
        classroom: form.classroom,
      };
      if (editId) await api.put(`/timetables/${editId}`, payload);
      else await api.post('/timetables', payload);
      addToast('Timetable slot saved');
      setOpen(false);
      loadAll();
    } catch (err) {
      addToast(err.response?.data?.message || 'Conflict detected', 'error');
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this timetable slot?')) return;
    await api.delete(`/timetables/${id}`);
    addToast('Slot deleted');
    loadAll();
  };

  const columns = [
    { header: 'Day', accessor: 'dayOfWeek', sortKey: 'dayOfWeek' },
    { header: 'Time', render: (r) => `${String(r.startTime).slice(0, 5)} – ${String(r.endTime).slice(0, 5)}` },
    { header: 'Subject', render: (r) => `${r.subjectCode} · ${r.subjectName}` },
    { header: 'Class', render: (r) => `${r.departmentCode} S${r.semesterNumber}-${r.sectionName}` },
    { header: 'Faculty', accessor: 'facultyName' },
    { header: 'Room', accessor: 'classroom' },
    {
      header: 'Actions',
      render: (r) => (
        <div className="flex gap-1.5">
          <Button size="sm" variant="secondary" onClick={() => {
            setEditId(r.id);
            setForm({
              departmentId: r.departmentId, semesterId: r.semesterId, sectionId: r.sectionId,
              subjectId: r.subjectId, facultyId: r.facultyId, dayOfWeek: r.dayOfWeek,
              startTime: String(r.startTime).slice(0, 5), endTime: String(r.endTime).slice(0, 5), classroom: r.classroom,
            });
            setOpen(true);
          }}><Edit2 className="h-3.5 w-3.5" /></Button>
          <Button size="sm" variant="danger" onClick={() => handleDelete(r.id)}><Trash2 className="h-3.5 w-3.5" /></Button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Timetable Management"
        subtitle="Create weekly schedules with automatic faculty, room, and section conflict detection"
        actions={
          <>
            <Button variant="secondary" onClick={() => setView(view === 'grid' ? 'table' : 'grid')}>
              Switch to {view === 'grid' ? 'Table' : 'Weekly Grid'}
            </Button>
            <Button theme="admin" onClick={() => { setEditId(null); setOpen(true); }}>
              <Plus className="h-4 w-4" /> Add Timetable Slot
            </Button>
          </>
        }
      />

      {view === 'grid' ? <TimetableGrid slots={slots} /> : <DataTable columns={columns} data={slots} loading={loading} />}

      <Modal open={open} onClose={() => setOpen(false)} title={editId ? 'Edit Timetable Slot' : 'Create Timetable Slot'}>
        <form onSubmit={handleSave} className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <Select label="Department" required value={form.departmentId} onChange={(e) => setForm({ ...form, departmentId: e.target.value })}>
            <option value="">Select</option>
            {departments.map((d) => <option key={d.id} value={d.id}>{d.code}</option>)}
          </Select>
          <Select label="Semester" required value={form.semesterId} onChange={(e) => setForm({ ...form, semesterId: e.target.value })}>
            <option value="">Select</option>
            {semesters.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </Select>
          <Select label="Section" required value={form.sectionId} onChange={(e) => setForm({ ...form, sectionId: e.target.value })}>
            <option value="">Select</option>
            {sections.map((s) => <option key={s.id} value={s.id}>{s.departmentCode} S{s.semesterNumber}-{s.name}</option>)}
          </Select>
          <Select label="Subject" required value={form.subjectId} onChange={(e) => setForm({ ...form, subjectId: e.target.value })}>
            <option value="">Select</option>
            {subjects.map((s) => <option key={s.id} value={s.id}>{s.subjectCode} — {s.name}</option>)}
          </Select>
          <Select label="Faculty" required value={form.facultyId} onChange={(e) => setForm({ ...form, facultyId: e.target.value })}>
            <option value="">Select</option>
            {faculty.map((f) => <option key={f.id} value={f.id}>{f.facultyId} — {f.fullName}</option>)}
          </Select>
          <Select label="Day of Week" required value={form.dayOfWeek} onChange={(e) => setForm({ ...form, dayOfWeek: e.target.value })}>
            {['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'].map((d) => (
              <option key={d} value={d}>{d}</option>
            ))}
          </Select>
          <Input label="Start Time" type="time" required value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
          <Input label="End Time" type="time" required value={form.endTime} onChange={(e) => setForm({ ...form, endTime: e.target.value })} />
          <Input label="Classroom" required value={form.classroom} onChange={(e) => setForm({ ...form, classroom: e.target.value })} className="sm:col-span-2" />
          <div className="sm:col-span-2 flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setOpen(false)}>Cancel</Button>
            <Button type="submit" theme="admin">Save Slot</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
