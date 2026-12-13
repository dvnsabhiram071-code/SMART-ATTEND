import React, { useEffect, useState } from 'react';
import { QrCode, StopCircle, Users, Clock, Copy } from 'lucide-react';
import api from '../../api/client';
import { Card, Button, Badge, PageHeader, Input, Select } from '../../components/ui/UI';
import { useToast } from '../../context/ToastContext';

export function QRAttendancePage() {
  const [assignments, setAssignments] = useState([]);
  const [assignmentId, setAssignmentId] = useState('');
  const [topic, setTopic] = useState('');
  const [room, setRoom] = useState('CS-201');
  const [expiryMinutes, setExpiryMinutes] = useState(10);
  const [activeQr, setActiveQr] = useState(null);
  const [history, setHistory] = useState([]);
  const [starting, setStarting] = useState(false);
  const { addToast } = useToast();

  const loadData = async () => {
    const [aRes, sRes] = await Promise.all([api.get('/faculty/assignments'), api.get('/qr/sessions')]);
    setAssignments(aRes.data);
    if (!assignmentId && aRes.data[0]) setAssignmentId(String(aRes.data[0].id));
    setHistory(sRes.data);
    const live = sRes.data.find((q) => q.active);
    if (live) setActiveQr(live);
  };

  useEffect(() => {
    loadData();
  }, []);

  // Poll active QR session every 3 seconds for live scan count
  useEffect(() => {
    if (!activeQr?.active) return;
    const timer = setInterval(async () => {
      try {
        const res = await api.get(`/qr/${activeQr.id}`);
        setActiveQr(res.data);
      } catch {}
    }, 3000);
    return () => clearInterval(timer);
  }, [activeQr?.id, activeQr?.active]);

  const startSession = async (e) => {
    e.preventDefault();
    setStarting(true);
    try {
      const res = await api.post('/qr/start', {
        facultyAssignmentId: Number(assignmentId),
        topic: topic || 'QR Live Class',
        room,
        expiryMinutes: Number(expiryMinutes),
      });
      setActiveQr(res.data);
      addToast('Live QR attendance session started');
      loadData();
    } catch (err) {
      addToast(err.response?.data?.message || 'Unable to start QR session', 'error');
    } finally {
      setStarting(false);
    }
  };

  const closeSession = async () => {
    if (!activeQr) return;
    try {
      const res = await api.post(`/qr/${activeQr.id}/close`);
      setActiveQr(res.data);
      addToast('QR session closed and remaining students marked absent');
      loadData();
    } catch {
      addToast('Failed to close QR session', 'error');
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Dynamic QR Attendance"
        subtitle="Generate expiring classroom QR codes with duplicate-scan protection and live scan review"
      />

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card className="p-6 space-y-4">
          <h3 className="font-display font-bold text-base">Launch New QR Session</h3>
          <form onSubmit={startSession} className="space-y-4">
            <Select label="Select Allocated Class" value={assignmentId} onChange={(e) => setAssignmentId(e.target.value)}>
              {assignments.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.subjectCode} {a.subjectName} — {a.departmentCode} S{a.semesterNumber}-{a.sectionName}
                </option>
              ))}
            </Select>
            <Input label="Session Topic" placeholder="e.g. Dynamic Programming" value={topic} onChange={(e) => setTopic(e.target.value)} />
            <div className="grid grid-cols-2 gap-3">
              <Input label="Room" value={room} onChange={(e) => setRoom(e.target.value)} />
              <Input label="Expiry (Minutes)" type="number" min={1} max={60} value={expiryMinutes} onChange={(e) => setExpiryMinutes(e.target.value)} />
            </div>
            <Button type="submit" theme="faculty" loading={starting} className="w-full">
              <QrCode className="h-4 w-4" /> Generate Temporary QR Code
            </Button>
          </form>
        </Card>

        <Card className="p-6 flex flex-col items-center justify-center text-center space-y-4">
          {activeQr ? (
            <>
              <div className="flex items-center gap-2">
                <Badge variant={activeQr.active ? 'emerald' : 'neutral'}>
                  {activeQr.active ? 'ACTIVE SESSION' : 'CLOSED'}
                </Badge>
                <Badge variant="blue"><Users className="h-3 w-3" /> {activeQr.scanCount} Scans</Badge>
              </div>

              <img src={activeQr.qrImageBase64} alt="QR Code" className="w-56 h-56 rounded-2xl border border-slate-200 p-2 bg-white" />

              <div className="space-y-1">
                <p className="text-sm font-bold">{activeQr.subjectName} ({activeQr.departmentCode} S{activeQr.semesterNumber}-{activeQr.sectionName})</p>
                <div className="inline-flex items-center gap-2 px-3 py-1 rounded-lg bg-slate-100 dark:bg-slate-800 text-xs font-mono">
                  <span>{activeQr.token}</span>
                  <button
                    onClick={() => { navigator.clipboard.writeText(activeQr.token); addToast('QR token copied'); }}
                    className="text-emerald-600 hover:text-emerald-700"
                  >
                    <Copy className="h-3.5 w-3.5" />
                  </button>
                </div>
                <p className="text-xs text-slate-500 flex items-center justify-center gap-1 pt-1">
                  <Clock className="h-3.5 w-3.5" /> Expires: {new Date(activeQr.expiresAt).toLocaleTimeString()}
                </p>
              </div>

              {activeQr.active && (
                <Button variant="danger" onClick={closeSession}>
                  <StopCircle className="h-4 w-4" /> Close Session & Finalize
                </Button>
              )}

              {activeQr.scans?.length > 0 && (
                <div className="w-full text-left pt-4 border-t border-slate-100 dark:border-slate-800">
                  <p className="text-xs font-bold uppercase tracking-wider text-slate-400 mb-2">Live Scanned Students</p>
                  <div className="max-h-36 overflow-y-auto space-y-1.5">
                    {activeQr.scans.map((sc) => (
                      <div key={sc.id} className="flex items-center justify-between text-xs bg-emerald-50/70 dark:bg-emerald-950/40 px-3 py-1.5 rounded-lg">
                        <span className="font-semibold">{sc.studentId} — {sc.studentName}</span>
                        <span className="text-slate-500">{new Date(sc.scannedAt).toLocaleTimeString()}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </>
          ) : (
            <div className="py-12 text-slate-400 space-y-2">
              <QrCode className="h-12 w-12 mx-auto opacity-40" />
              <p className="text-sm font-medium">No active QR session</p>
              <p className="text-xs">Start a QR session on the left to project it to students.</p>
            </div>
          )}
        </Card>
      </div>

      <Card className="p-5 space-y-3">
        <h3 className="font-display font-bold text-sm">QR Attendance Session History</h3>
        {history.length === 0 ? (
          <p className="text-xs text-slate-400 py-4 text-center">No QR sessions launched yet.</p>
        ) : (
          <div className="divide-y divide-slate-100 dark:divide-slate-800">
            {history.map((q) => (
              <div key={q.id} className="py-3 flex flex-wrap items-center justify-between gap-3 text-xs">
                <div>
                  <p className="font-bold text-slate-900 dark:text-white">
                    {q.subjectCode} · {q.subjectName} ({q.departmentCode} S{q.semesterNumber}-{q.sectionName})
                  </p>
                  <p className="text-slate-500 font-mono">{q.token} · Expires {new Date(q.expiresAt).toLocaleString()}</p>
                </div>
                <div className="flex items-center gap-2">
                  <Badge variant="blue">{q.scanCount} scans</Badge>
                  <Badge variant={q.active ? 'emerald' : 'neutral'}>{q.active ? 'ACTIVE' : 'CLOSED'}</Badge>
                  <Button size="sm" variant="secondary" onClick={() => setActiveQr(q)}>View</Button>
                </div>
              </div>
            ))}
          </div>
        )}
      </Card>
    </div>
  );
}
