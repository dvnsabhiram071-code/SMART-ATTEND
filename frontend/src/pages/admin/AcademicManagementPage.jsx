import React, { useEffect, useState } from 'react';
import { Plus, Trash2, Edit2, CheckCircle2 } from 'lucide-react';
import api from '../../api/client';
import { Button, Badge, PageHeader, Modal, Input, Select } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { useToast } from '../../context/ToastContext';

export function AcademicManagementPage({ initialTab = 'departments' }) {
  const [tab, setTab] = useState(initialTab);
  const [departments, setDepartments] = useState([]);
  const [semesters, setSemesters] = useState([]);
  const [sections, setSections] = useState([]);
  const [subjects, setSubjects] = useState([]);
  const [years, setYears] = useState([]);
  const [loading, setLoading] = useState(true);

  const [modalOpen, setModalOpen] = useState(false);
  const [editId, setEditId] = useState(null);
  const [form, setForm] = useState({});
  const [saving, setSaving] = useState(false);
  const { addToast } = useToast();

  useEffect(() => {
    setTab(initialTab);
  }, [initialTab]);

  const loadAll = async () => {
    setLoading(true);
    try {
      const [d, sem, sec, sub, ay] = await Promise.all([
        api.get('/departments'),
        api.get('/semesters'),
        api.get('/sections'),
        api.get('/subjects'),
        api.get('/academic-years'),
      ]);
      setDepartments(d.data);
      setSemesters(sem.data);
      setSections(sec.data);
      setSubjects(sub.data);
      setYears(ay.data);
    } catch {
      addToast('Failed to load academic catalog', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const openCreate = () => {
    setEditId(null);
    if (tab === 'departments') setForm({ code: '', name: '', headName: '', description: '', active: true });
    if (tab === 'semesters') setForm({ semesterNumber: 1, name: '1st Semester', active: true });
    if (tab === 'sections') setForm({ name: 'A', departmentId: departments[0]?.id || '', semesterId: semesters[0]?.id || '', capacity: 60, active: true });
    if (tab === 'subjects') setForm({ subjectCode: '', name: '', credits: 4, departmentId: departments[0]?.id || '', semesterId: semesters[0]?.id || '', description: '', active: true });
    if (tab === 'years') setForm({ yearLabel: '2027-2028', startDate: '2027-07-01', endDate: '2028-05-31', active: false });
    setModalOpen(true);
  };

  const openEdit = (row) => {
    setEditId(row.id);
    setForm({ ...row });
    setModalOpen(true);
  };

  const endpointMap = {
    departments: '/departments',
    semesters: '/semesters',
    sections: '/sections',
    subjects: '/subjects',
    years: '/academic-years',
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      const ep = endpointMap[tab];
      const payload = { ...form };
      if (payload.departmentId) payload.departmentId = Number(payload.departmentId);
      if (payload.semesterId) payload.semesterId = Number(payload.semesterId);
      if (payload.semesterNumber) payload.semesterNumber = Number(payload.semesterNumber);
      if (payload.capacity) payload.capacity = Number(payload.capacity);
      if (payload.credits) payload.credits = Number(payload.credits);

      if (editId) await api.put(`${ep}/${editId}`, payload);
      else await api.post(ep, payload);

      addToast('Saved successfully');
      setModalOpen(false);
      loadAll();
    } catch (err) {
      addToast(err.response?.data?.message || 'Save failed', 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this record?')) return;
    try {
      await api.delete(`${endpointMap[tab]}/${id}`);
      addToast('Deleted successfully');
      loadAll();
    } catch (err) {
      addToast(err.response?.data?.message || 'Cannot delete record in use', 'error');
    }
  };

  const activateYear = async (id) => {
    try {
      await api.patch(`/academic-years/${id}/activate`);
      addToast('Active academic year updated');
      loadAll();
    } catch {
      addToast('Failed to activate academic year', 'error');
    }
  };

  const tabs = [
    { key: 'departments', label: 'Departments' },
    { key: 'semesters', label: 'Semesters' },
    { key: 'sections', label: 'Sections' },
    { key: 'subjects', label: 'Subjects' },
    { key: 'years', label: 'Academic Years' },
  ];

  const config = {
    departments: {
      data: departments,
      columns: [
        { header: 'Code', accessor: 'code', sortKey: 'code' },
        { header: 'Department Name', accessor: 'name', sortKey: 'name' },
        { header: 'HOD', accessor: 'headName' },
        { header: 'Status', render: (r) => <Badge variant={r.active ? 'emerald' : 'neutral'}>{r.active ? 'Active' : 'Inactive'}</Badge> },
        { header: 'Actions', render: (r) => (
          <div className="flex gap-2">
            <Button size="sm" variant="secondary" onClick={() => openEdit(r)}><Edit2 className="h-3.5 w-3.5" /></Button>
            <Button size="sm" variant="danger" onClick={() => handleDelete(r.id)}><Trash2 className="h-3.5 w-3.5" /></Button>
          </div>
        )},
      ],
    },
    semesters: {
      data: semesters,
      columns: [
        { header: 'Sem #', accessor: 'semesterNumber', sortKey: 'semesterNumber' },
        { header: 'Name', accessor: 'name' },
        { header: 'Status', render: (r) => <Badge variant={r.active ? 'emerald' : 'neutral'}>{r.active ? 'Active' : 'Inactive'}</Badge> },
        { header: 'Actions', render: (r) => <Button size="sm" variant="secondary" onClick={() => openEdit(r)}><Edit2 className="h-3.5 w-3.5" /></Button> },
      ],
    },
    sections: {
      data: sections,
      columns: [
        { header: 'Section', accessor: 'name', sortKey: 'name' },
        { header: 'Department', accessor: 'departmentCode', sortKey: 'departmentCode' },
        { header: 'Semester', accessor: 'semesterName' },
        { header: 'Capacity', accessor: 'capacity' },
        { header: 'Actions', render: (r) => (
          <div className="flex gap-2">
            <Button size="sm" variant="secondary" onClick={() => openEdit(r)}><Edit2 className="h-3.5 w-3.5" /></Button>
            <Button size="sm" variant="danger" onClick={() => handleDelete(r.id)}><Trash2 className="h-3.5 w-3.5" /></Button>
          </div>
        )},
      ],
    },
    subjects: {
      data: subjects,
      columns: [
        { header: 'Code', accessor: 'subjectCode', sortKey: 'subjectCode' },
        { header: 'Subject Name', accessor: 'name', sortKey: 'name' },
        { header: 'Department', accessor: 'departmentCode' },
        { header: 'Semester', accessor: 'semesterNumber' },
        { header: 'Credits', accessor: 'credits' },
        { header: 'Actions', render: (r) => (
          <div className="flex gap-2">
            <Button size="sm" variant="secondary" onClick={() => openEdit(r)}><Edit2 className="h-3.5 w-3.5" /></Button>
            <Button size="sm" variant="danger" onClick={() => handleDelete(r.id)}><Trash2 className="h-3.5 w-3.5" /></Button>
          </div>
        )},
      ],
    },
    years: {
      data: years,
      columns: [
        { header: 'Academic Year', accessor: 'yearLabel', sortKey: 'yearLabel' },
        { header: 'Start Date', accessor: 'startDate' },
        { header: 'End Date', accessor: 'endDate' },
        { header: 'Status', render: (r) => <Badge variant={r.active ? 'emerald' : 'neutral'}>{r.active ? 'Active' : 'Inactive'}</Badge> },
        { header: 'Actions', render: (r) => (
          <div className="flex gap-2">
            {!r.active && <Button size="sm" theme="faculty" onClick={() => activateYear(r.id)}><CheckCircle2 className="h-3.5 w-3.5" /> Set Active</Button>}
            <Button size="sm" variant="secondary" onClick={() => openEdit(r)}><Edit2 className="h-3.5 w-3.5" /></Button>
          </div>
        )},
      ],
    },
  }[tab];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Academic Structure Management"
        subtitle="Manage university departments, semesters, sections, subjects, and academic years"
        actions={
          <Button theme="admin" onClick={openCreate}>
            <Plus className="h-4 w-4" /> Add {tabs.find((t) => t.key === tab)?.label.slice(0, -1)}
          </Button>
        }
      />

      <div className="flex flex-wrap gap-2">
        {tabs.map((t) => (
          <button
            key={t.key}
            onClick={() => setTab(t.key)}
            className={`px-4 py-2 rounded-xl text-xs font-semibold transition-colors ${
              tab === t.key
                ? 'bg-blue-700 text-white shadow-sm'
                : 'bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 text-slate-600 dark:text-slate-300 hover:bg-slate-50'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      <DataTable columns={config.columns} data={config.data} loading={loading} />

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={`${editId ? 'Edit' : 'Add'} ${tab}`}>
        <form onSubmit={handleSave} className="space-y-4">
          {tab === 'departments' && (
            <>
              <div className="space-y-1">
                <Input
                  label="Department Code (Letters Only, e.g. CSE, ECE)"
                  placeholder="e.g. CSE"
                  maxLength={10}
                  required
                  value={form.code || ''}
                  onChange={(e) => setForm({ ...form, code: e.target.value.toUpperCase().replace(/[^A-Z]/g, '') })}
                />
                <p className="text-[11px] text-slate-500">
                  Used in Student Registration IDs like <code className="font-mono font-semibold">KUB26CSE001</code> or <code className="font-mono font-semibold">KUB25ECE001</code> (do not include year/numbers).
                </p>
              </div>
              <Input label="Department Name" placeholder="e.g. Computer Science & Engineering" required value={form.name || ''} onChange={(e) => setForm({ ...form, name: e.target.value })} />
              <Input label="Head of Department" value={form.headName || ''} onChange={(e) => setForm({ ...form, headName: e.target.value })} />
              <Input label="Description" value={form.description || ''} onChange={(e) => setForm({ ...form, description: e.target.value })} />
            </>
          )}
          {tab === 'semesters' && (
            <>
              <Input label="Semester Number (1-8)" type="number" min={1} max={8} required value={form.semesterNumber || 1} onChange={(e) => setForm({ ...form, semesterNumber: e.target.value })} />
              <Input label="Semester Name" required value={form.name || ''} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            </>
          )}
          {tab === 'sections' && (
            <>
              <Input label="Section Name (e.g. A, B, C)" required value={form.name || ''} onChange={(e) => setForm({ ...form, name: e.target.value })} />
              <Select label="Department" required value={form.departmentId || ''} onChange={(e) => setForm({ ...form, departmentId: e.target.value })}>
                <option value="">Select department</option>
                {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
              </Select>
              <Select label="Semester" required value={form.semesterId || ''} onChange={(e) => setForm({ ...form, semesterId: e.target.value })}>
                <option value="">Select semester</option>
                {semesters.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
              </Select>
              <Input label="Capacity" type="number" value={form.capacity || 60} onChange={(e) => setForm({ ...form, capacity: e.target.value })} />
            </>
          )}
          {tab === 'subjects' && (
            <>
              <Input label="Subject Code" required value={form.subjectCode || ''} onChange={(e) => setForm({ ...form, subjectCode: e.target.value })} />
              <Input label="Subject Name" required value={form.name || ''} onChange={(e) => setForm({ ...form, name: e.target.value })} />
              <Select label="Department" required value={form.departmentId || ''} onChange={(e) => setForm({ ...form, departmentId: e.target.value })}>
                <option value="">Select department</option>
                {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
              </Select>
              <Select label="Semester" required value={form.semesterId || ''} onChange={(e) => setForm({ ...form, semesterId: e.target.value })}>
                <option value="">Select semester</option>
                {semesters.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
              </Select>
              <Input label="Credits" type="number" min={1} max={10} value={form.credits || 4} onChange={(e) => setForm({ ...form, credits: e.target.value })} />
            </>
          )}
          {tab === 'years' && (
            <>
              <Input label="Academic Year Label (e.g. 2026-2027)" required value={form.yearLabel || ''} onChange={(e) => setForm({ ...form, yearLabel: e.target.value })} />
              <Input label="Start Date" type="date" required value={form.startDate || ''} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
              <Input label="End Date" type="date" required value={form.endDate || ''} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
            </>
          )}
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit" theme="admin" loading={saving}>Save</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
