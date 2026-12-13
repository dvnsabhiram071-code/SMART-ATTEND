import React, { useEffect, useState } from 'react';
import { Bell, CheckCheck, Send } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, Badge, PageHeader, Modal, Input, Select, EmptyState, Skeleton } from '../ui/UI';
import { useToast } from '../../context/ToastContext';

export function NotificationsView({ roleTheme = 'admin', canCompose = false }) {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [open, setOpen] = useState(false);
  const [departments, setDepartments] = useState([]);
  const [sections, setSections] = useState([]);
  const [form, setForm] = useState({
    title: '',
    message: '',
    type: 'ANNOUNCEMENT',
    targetAudience: 'ALL',
    targetDepartmentId: '',
    targetSectionId: '',
  });
  const [sending, setSending] = useState(false);
  const { addToast } = useToast();

  const load = async () => {
    setLoading(true);
    try {
      const res = await api.get('/notifications');
      setItems(res.data);
      if (canCompose) {
        const [dRes, sRes] = await Promise.all([api.get('/departments'), api.get('/sections')]);
        setDepartments(dRes.data);
        setSections(sRes.data);
      }
    } catch {
      addToast('Failed to load notifications', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const markRead = async (id) => {
    try {
      await api.patch(`/notifications/${id}/read`);
      setItems((prev) => prev.map((n) => (n.id === id ? { ...n, read: true } : n)));
    } catch {
      addToast('Could not mark as read', 'error');
    }
  };

  const handleSend = async (e) => {
    e.preventDefault();
    setSending(true);
    try {
      await api.post('/notifications', {
        title: form.title,
        message: form.message,
        type: form.type,
        targetAudience: form.targetAudience,
        targetDepartmentId: form.targetDepartmentId ? Number(form.targetDepartmentId) : null,
        targetSectionId: form.targetSectionId ? Number(form.targetSectionId) : null,
      });
      addToast('Notification dispatched successfully');
      setOpen(false);
      setForm({ title: '', message: '', type: 'ANNOUNCEMENT', targetAudience: 'ALL', targetDepartmentId: '', targetSectionId: '' });
      load();
    } catch (err) {
      addToast(err.response?.data?.message || 'Failed to send notification', 'error');
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Notifications & Announcements"
        subtitle="University notices, attendance alerts, and timetable updates"
        actions={
          canCompose && (
            <Button theme={roleTheme} onClick={() => setOpen(true)}>
              <Send className="h-4 w-4" /> Send Notification
            </Button>
          )
        }
      />

      {loading ? (
        <div className="space-y-3">
          <Skeleton className="h-24" />
          <Skeleton className="h-24" />
        </div>
      ) : items.length === 0 ? (
        <Card>
          <EmptyState icon={Bell} title="No notifications yet" description="Announcements and alerts will appear here." />
        </Card>
      ) : (
        <div className="space-y-3">
          {items.map((n) => (
            <Card key={n.id} className={`p-5 ${!n.read ? 'border-l-4 border-l-blue-600' : ''}`}>
              <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-3">
                <div className="space-y-1.5">
                  <div className="flex flex-wrap items-center gap-2">
                    <h3 className="text-sm font-bold text-slate-900 dark:text-white">{n.title}</h3>
                    <Badge variant={n.type === 'ATTENDANCE_ALERT' ? 'red' : n.type === 'TIMETABLE' ? 'amber' : 'blue'}>
                      {n.type}
                    </Badge>
                    <Badge variant="neutral">{n.targetAudience}</Badge>
                  </div>
                  <p className="text-sm text-slate-600 dark:text-slate-300 leading-relaxed">{n.message}</p>
                  <p className="text-xs text-slate-400">
                    From {n.senderName} · {new Date(n.createdAt).toLocaleString()}
                  </p>
                </div>
                {!n.read && (
                  <Button variant="secondary" size="sm" onClick={() => markRead(n.id)}>
                    <CheckCheck className="h-3.5 w-3.5" /> Mark Read
                  </Button>
                )}
              </div>
            </Card>
          ))}
        </div>
      )}

      <Modal open={open} onClose={() => setOpen(false)} title="Broadcast Notification" subtitle="Send announcement to university portals">
        <form onSubmit={handleSend} className="space-y-4">
          <Input label="Title" required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          <div className="space-y-1.5">
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">Message</label>
            <textarea
              required
              rows={4}
              value={form.message}
              onChange={(e) => setForm({ ...form, message: e.target.value })}
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-800 px-3.5 py-2 text-sm"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Select label="Type" value={form.type} onChange={(e) => setForm({ ...form, type: e.target.value })}>
              <option value="ANNOUNCEMENT">Announcement</option>
              <option value="ATTENDANCE_ALERT">Attendance Alert</option>
              <option value="TIMETABLE">Timetable Update</option>
              <option value="FACULTY_MSG">Faculty Message</option>
              <option value="SYSTEM">System</option>
            </Select>
            <Select label="Audience" value={form.targetAudience} onChange={(e) => setForm({ ...form, targetAudience: e.target.value })}>
              <option value="ALL">All Users</option>
              <option value="ALL_STUDENTS">All Students</option>
              <option value="ALL_FACULTY">All Faculty</option>
              <option value="DEPARTMENT">Department</option>
              <option value="SECTION">Section</option>
            </Select>
          </div>
          {form.targetAudience === 'DEPARTMENT' && (
            <Select label="Department" required value={form.targetDepartmentId} onChange={(e) => setForm({ ...form, targetDepartmentId: e.target.value })}>
              <option value="">Select department</option>
              {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
            </Select>
          )}
          {form.targetAudience === 'SECTION' && (
            <Select label="Section" required value={form.targetSectionId} onChange={(e) => setForm({ ...form, targetSectionId: e.target.value })}>
              <option value="">Select section</option>
              {sections.map((s) => <option key={s.id} value={s.id}>{s.departmentCode} Sem {s.semesterNumber} - Sec {s.name}</option>)}
            </Select>
          )}
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setOpen(false)}>Cancel</Button>
            <Button type="submit" theme={roleTheme} loading={sending}>Send Notification</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
