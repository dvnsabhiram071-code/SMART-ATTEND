import React, { useEffect, useRef, useState } from 'react';
import { Plus, Upload, Download, Eye, Edit2, UserCheck, UserX, RefreshCw } from 'lucide-react';
import api, { downloadFile } from '../../api/client';
import { Card, Button, StatusBadge, PageHeader, Modal, Input, Select } from '../../components/ui/UI';
import { DataTable } from '../../components/ui/DataTable';
import { AccountResultModal, EmailDeliveryBadge } from '../../components/admin/AccountResultModal';
import { useInstitution } from '../../context/InstitutionContext';
import { useToast } from '../../context/ToastContext';

export function FacultyPage({ initialAction = null }) {
  const [facultyList, setFacultyList] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [loading, setLoading] = useState(true);

  const [formOpen, setFormOpen] = useState(false);
  const [editItem, setEditItem] = useState(null);
  const [viewItem, setViewItem] = useState(null);
  const [resultItem, setResultItem] = useState(null);
  const [confirmDeactivate, setConfirmDeactivate] = useState(null);
  const [form, setForm] = useState({
    fullName: '', email: '', mobileNumber: '', departmentId: '', designation: 'Assistant Professor', qualification: '',
  });
  const [saving, setSaving] = useState(false);
  const [resendingId, setResendingId] = useState(null);
  const fileRef = useRef(null);
  const { subdomain } = useInstitution();
  const { addToast } = useToast();

  const loadData = async () => {
    setLoading(true);
    try {
      const [fRes, dRes] = await Promise.all([
        api.get(`/admin/faculty?page=0&size=200${departmentFilter ? `&departmentId=${departmentFilter}` : ''}`),
        api.get('/departments'),
      ]);
      setFacultyList(fRes.data.content || []);
      setDepartments(dRes.data);
    } catch {
      addToast('Failed to load faculty', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [departmentFilter]);

  useEffect(() => {
    if (initialAction === 'add' && departments.length > 0 && !formOpen) {
      openCreate();
    }
  }, [initialAction, departments.length]);

  const openCreate = () => {
    setEditItem(null);
    setForm({
      fullName: '', email: '', mobileNumber: '', departmentId: departments[0]?.id || '',
      designation: 'Assistant Professor', qualification: '',
    });
    setFormOpen(true);
  };

  const openEdit = (f) => {
    setEditItem(f);
    setForm({
      fullName: f.fullName, email: f.email, mobileNumber: f.mobileNumber,
      departmentId: f.departmentId, designation: f.designation, qualification: f.qualification || '',
    });
    setFormOpen(true);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      const payload = {
        ...form,
        departmentId: Number(form.departmentId),
        institutionSubdomain: subdomain || undefined,
      };
      if (editItem) {
        await api.put(`/admin/faculty/${editItem.id}`, payload);
        addToast('Faculty updated');
        setFormOpen(false);
      } else {
        const res = await api.post('/admin/faculty', payload);
        setFormOpen(false);
        setResultItem(res.data);
        if (res.data.emailDeliveryStatus === 'SENT') {
          addToast(`Created ${res.data.facultyId} and emailed temporary credentials.`);
        } else {
          addToast(`Created ${res.data.facultyId}, but email delivery failed.`, 'error');
        }
      }
      loadData();
    } catch (err) {
      addToast(err.response?.data?.message || 'Save failed', 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleResendCredentials = async (f) => {
    setResendingId(f.id);
    try {
      const res = await api.post(`/admin/faculty/${f.id}/resend-credentials`);
      if (resultItem?.id === f.id) setResultItem(res.data);
      if (viewItem?.id === f.id) setViewItem(res.data);
      if (res.data.emailDeliveryStatus === 'SENT') {
        addToast(`New 24h temporary password emailed to ${res.data.email}`);
      } else {
        addToast(`Credentials regenerated, but SMTP failed: ${res.data.emailDeliveryError}`, 'error');
      }
      loadData();
    } catch (err) {
      addToast(err.response?.data?.message || 'Failed to resend credentials', 'error');
    } finally {
      setResendingId(null);
    }
  };

  const applyStatusChange = async (f, nextStatus) => {
    try {
      const res = await api.patch(`/admin/faculty/${f.id}/status?status=${nextStatus}`);
      addToast(`Faculty account ${nextStatus}`);
      if (resultItem?.id === f.id) setResultItem(res.data);
      if (viewItem?.id === f.id) setViewItem(res.data);
      setConfirmDeactivate(null);
      loadData();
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
      const res = await api.post('/admin/faculty/import', fd, { headers: { 'Content-Type': 'multipart/form-data' } });
      addToast(`Imported ${res.data.importedCount} faculty members`);
      loadData();
    } catch {
      addToast('Excel import failed', 'error');
    }
    e.target.value = '';
  };

  const columns = [
    { header: 'Faculty ID', accessor: 'facultyId', sortKey: 'facultyId', render: (r) => <span className="font-mono font-bold text-blue-700 dark:text-blue-400">{r.facultyId}</span> },
    { header: 'Full Name', accessor: 'fullName', sortKey: 'fullName' },
    { header: 'Email', accessor: 'email' },
    { header: 'Mobile', accessor: 'mobileNumber' },
    { header: 'Department', accessor: 'departmentCode', sortKey: 'departmentCode' },
    { header: 'Designation', accessor: 'designation' },
    { header: 'Email Delivery', render: (r) => <EmailDeliveryBadge status={r.emailDeliveryStatus} /> },
    { header: 'Status', render: (r) => <StatusBadge status={r.accountStatus} /> },
    {
      header: 'Actions',
      render: (r) => (
        <div className="flex items-center gap-1.5">
          <Button size="sm" variant="secondary" title="View Details" onClick={() => setViewItem(r)}><Eye className="h-3.5 w-3.5" /></Button>
          <Button size="sm" variant="secondary" title="Resend Temporary Password" loading={resendingId === r.id} onClick={() => handleResendCredentials(r)}><RefreshCw className="h-3.5 w-3.5" /></Button>
          <Button size="sm" variant="secondary" title="Edit" onClick={() => openEdit(r)}><Edit2 className="h-3.5 w-3.5" /></Button>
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

  return (
    <div className="space-y-6">
      <PageHeader
        title="Faculty Management"
        subtitle="Provision faculty profiles, generate sequential Faculty IDs, and dispatch temporary login credentials"
        actions={
          <>
            <input ref={fileRef} type="file" accept=".xlsx,.xls" onChange={handleExcelImport} className="hidden" />
            <Button variant="secondary" onClick={() => fileRef.current?.click()}><Upload className="h-4 w-4" /> Import Excel</Button>
            <Button variant="secondary" onClick={() => downloadFile('/admin/faculty/export', 'smartattend-faculty.xlsx')}><Download className="h-4 w-4" /> Export Excel</Button>
            <Button theme="admin" onClick={openCreate}><Plus className="h-4 w-4" /> Add Faculty</Button>
          </>
        }
      />

      <Card className="p-4 max-w-sm">
        <Select label="Filter by Department" value={departmentFilter} onChange={(e) => setDepartmentFilter(e.target.value)}>
          <option value="">All Departments</option>
          {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
        </Select>
      </Card>

      <DataTable
        columns={columns}
        data={facultyList}
        loading={loading}
        searchPlaceholder="Search by Faculty ID, name, email, or mobile..."
        emptyTitle="No faculty accounts created yet"
        emptyDescription="Add departments first, then click Add Faculty to issue an ID and send temporary login credentials."
      />

      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={editItem ? `Edit Faculty (${editItem.facultyId})` : 'Add Faculty Member'}
        subtitle={editItem ? 'Update faculty details' : 'Unique Faculty ID and 24h temporary password will be generated on backend'}
      >
        <form onSubmit={handleSave} className="space-y-4">
          <Input label="Full Name" required value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} />
          <Input label="Email" type="email" required disabled={Boolean(editItem)} value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
          <Input label="Mobile Number" required value={form.mobileNumber} onChange={(e) => setForm({ ...form, mobileNumber: e.target.value })} />
          <Select label="Department" required value={form.departmentId} onChange={(e) => setForm({ ...form, departmentId: e.target.value })}>
            <option value="">Select department</option>
            {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
          </Select>
          <Input label="Designation" required value={form.designation} onChange={(e) => setForm({ ...form, designation: e.target.value })} />
          <Input label="Qualification" value={form.qualification} onChange={(e) => setForm({ ...form, qualification: e.target.value })} />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setFormOpen(false)}>Cancel</Button>
            <Button type="submit" theme="admin" loading={saving}>{editItem ? 'Save Changes' : 'Create Faculty & Email Credentials'}</Button>
          </div>
        </form>
      </Modal>

      <AccountResultModal
        account={resultItem}
        roleLabel="Faculty"
        codeValue={resultItem?.facultyId}
        onClose={() => setResultItem(null)}
        onResend={() => handleResendCredentials(resultItem)}
        onActivate={() => applyStatusChange(resultItem, 'ACTIVE')}
        onRequestDeactivate={() => setConfirmDeactivate(resultItem)}
        resending={resendingId === resultItem?.id}
      />

      <Modal open={Boolean(viewItem)} onClose={() => setViewItem(null)} title={viewItem?.fullName} subtitle={viewItem?.facultyId}>
        {viewItem && (
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3 text-sm">
              <div><span className="text-xs text-slate-400 block">Email</span><strong>{viewItem.email}</strong></div>
              <div><span className="text-xs text-slate-400 block">Mobile</span><strong>{viewItem.mobileNumber}</strong></div>
              <div><span className="text-xs text-slate-400 block">Department</span><strong>{viewItem.departmentName}</strong></div>
              <div><span className="text-xs text-slate-400 block">Designation</span><strong>{viewItem.designation}</strong></div>
              <div><span className="text-xs text-slate-400 block">Qualification</span><strong>{viewItem.qualification || 'N/A'}</strong></div>
              <div><span className="text-xs text-slate-400 block">Active Allocations</span><strong>{viewItem.assignedSubjectsCount}</strong></div>
              <div><span className="text-xs text-slate-400 block">Account Status</span><div className="mt-1"><StatusBadge status={viewItem.accountStatus} /></div></div>
              <div><span className="text-xs text-slate-400 block">Email Delivery</span><div className="mt-1"><EmailDeliveryBadge status={viewItem.emailDeliveryStatus} /></div></div>
            </div>
            <div className="flex flex-wrap justify-end gap-2 pt-3 border-t border-slate-100 dark:border-slate-800">
              <Button size="sm" variant="secondary" loading={resendingId === viewItem.id} onClick={() => handleResendCredentials(viewItem)}>
                <RefreshCw className="h-3.5 w-3.5" /> Resend Temporary Password
              </Button>
              {viewItem.accountStatus === 'ACTIVE' ? (
                <Button size="sm" variant="danger" onClick={() => setConfirmDeactivate(viewItem)}>
                  <UserX className="h-3.5 w-3.5" /> Deactivate Account
                </Button>
              ) : (
                <Button size="sm" theme="faculty" onClick={() => applyStatusChange(viewItem, 'ACTIVE')}>
                  <UserCheck className="h-3.5 w-3.5" /> Activate Account
                </Button>
              )}
            </div>
          </div>
        )}
      </Modal>

      <Modal
        open={Boolean(confirmDeactivate)}
        onClose={() => setConfirmDeactivate(null)}
        title="Confirm Account Deactivation"
        subtitle={confirmDeactivate ? `${confirmDeactivate.fullName} (${confirmDeactivate.facultyId})` : ''}
        size="sm"
      >
        <div className="space-y-4">
          <p className="text-sm text-slate-600 dark:text-slate-300">
            Are you sure you want to deactivate this faculty account? They will not be able to sign in or mark attendance until reactivated.
          </p>
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setConfirmDeactivate(null)}>Cancel</Button>
            <Button variant="danger" onClick={() => applyStatusChange(confirmDeactivate, 'INACTIVE')}>Confirm Deactivate</Button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
