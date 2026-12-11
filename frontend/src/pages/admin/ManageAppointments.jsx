import { useState } from 'react';
import { CalendarCheck, Search, AlertCircle, CheckCircle } from 'lucide-react';
import { useData } from '../../context/DataContext';
import { useTheme } from '../../context/ThemeContext';
import { updateAppointmentStatus } from '../../services/api';
import FloatingMedicalBg from '../../components/patient/dashboard/FloatingMedicalBg';

const STATUS_OPTIONS = ['BOOKED', 'COMPLETED', 'CANCELLED', 'NO_SHOW'];

const ManageAppointments = () => {
  const { allAppointments, invalidate } = useData();
  const { theme } = useTheme();
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [updatingId, setUpdatingId] = useState(null);
  const [message, setMessage] = useState({ text: '', type: '' });
  const dark = theme === 'dark';

  const flash = (text, type = 'success') => {
    setMessage({ text, type });
    setTimeout(() => setMessage({ text: '', type: '' }), 3000);
  };

  const handleStatusChange = async (appointmentId, newStatus) => {
    setUpdatingId(appointmentId);
    try {
      await updateAppointmentStatus(appointmentId, newStatus);
      await invalidate();
      flash(`Appointment #${appointmentId} updated to ${newStatus}`);
    } catch (err) {
      flash(err.response?.data?.message || 'Failed to update appointment status.', 'error');
    } finally {
      setUpdatingId(null);
    }
  };

  const filtered = (allAppointments || []).filter(a => {
    if (statusFilter !== 'ALL' && a.status !== statusFilter) return false;
    if (!searchQuery) return true;
    const q = searchQuery.toLowerCase();
    return (
      (a.patient?.name || a.patient?.user?.name || '').toLowerCase().includes(q) ||
      (a.doctor?.user?.name || '').toLowerCase().includes(q) ||
      (a.slot?.slotDate || '').includes(q)
    );
  });

  const muted = dark ? '#64748b' : '#7c3aed';
  const bg = dark ? '#060b18' : '#f9f8ff';
  const textCol = dark ? '#f1f5f9' : '#1e1b4b';
  const surface = dark ? '#0d1526' : '#ffffff';
  const border = dark ? 'rgba(255,255,255,0.07)' : 'rgba(139,92,246,0.1)';

  return (
    <div style={{ background: bg, minHeight: '100vh', color: textCol, position: 'relative' }}>
      <FloatingMedicalBg />
      <main style={{ flex: 1, padding: '60px 40px', position: 'relative', zIndex: 10 }}>
        {message.text && (
          <div style={{
            position: 'fixed', top: 30, right: 30, zIndex: 100, padding: '14px 22px', borderRadius: 14, fontWeight: 700,
            display: 'flex', alignItems: 'center', gap: 10,
            background: message.type === 'success' ? 'rgba(34,197,94,0.12)' : 'rgba(239,68,68,0.12)',
            color: message.type === 'success' ? '#22c55e' : '#ef4444'
          }}>
            {message.type === 'success' ? <CheckCircle size={18} /> : <AlertCircle size={18} />} {message.text}
          </div>
        )}

        <div style={{ marginBottom: 32 }}>
          <p style={{ fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.25em', color: muted, marginBottom: 8 }}>Administration</p>
          <h1 style={{ fontSize: 40, fontWeight: 900, letterSpacing: '-0.03em' }}>All Appointments</h1>
        </div>

        <div style={{ display: 'flex', gap: 16, flexWrap: 'wrap', marginBottom: 24, alignItems: 'center' }}>
          <div style={{ position: 'relative', maxWidth: 360, flex: '1 1 280px' }}>
            <Search size={18} style={{ position: 'absolute', left: 16, top: '50%', transform: 'translateY(-50%)', color: muted }} />
            <input
              placeholder="Filter by patient, doctor, or date..."
              value={searchQuery}
              onChange={e => setSearchQuery(e.target.value)}
              style={{ width: '100%', padding: '14px 20px 14px 48px', borderRadius: 16, background: surface, border: `1px solid ${border}`, color: textCol, fontWeight: 600, fontSize: 14, outline: 'none' }}
            />
          </div>
          <select
            value={statusFilter}
            onChange={e => setStatusFilter(e.target.value)}
            style={{ padding: '14px 18px', borderRadius: 16, background: surface, border: `1px solid ${border}`, color: textCol, fontWeight: 700, fontSize: 14 }}
          >
            <option value="ALL">All Statuses</option>
            {STATUS_OPTIONS.map(s => <option key={s} value={s}>{s}</option>)}
          </select>
        </div>

        <div style={{ background: surface, border: `1px solid ${border}`, borderRadius: 32, overflow: 'hidden' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left' }}>
            <thead>
              <tr style={{ borderBottom: `1px solid ${border}` }}>
                <th style={{ padding: '20px 24px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', color: muted }}>Patient</th>
                <th style={{ padding: '20px 24px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', color: muted }}>Doctor</th>
                <th style={{ padding: '20px 24px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', color: muted }}>Date & Time</th>
                <th style={{ padding: '20px 24px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', color: muted }}>Status</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((a, idx) => (
                <tr key={a.appointmentId || idx} style={{ borderBottom: idx < filtered.length - 1 ? `1px solid ${border}` : 'none' }}>
                  <td style={{ padding: '18px 24px', fontWeight: 800 }}>{a.patient?.name || a.patient?.user?.name || 'Patient'}</td>
                  <td style={{ padding: '18px 24px', fontWeight: 700 }}>{a.doctor?.user?.name || 'Doctor'}</td>
                  <td style={{ padding: '18px 24px', color: muted }}>{a.slot?.slotDate || '—'} · {a.slot?.startTime?.substring(0, 5) || '—'}</td>
                  <td style={{ padding: '18px 24px' }}>
                    <select
                      value={a.status}
                      disabled={updatingId === a.appointmentId}
                      onChange={e => handleStatusChange(a.appointmentId, e.target.value)}
                      style={{ padding: '8px 12px', borderRadius: 10, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol, fontWeight: 800, fontSize: 12 }}
                    >
                      {STATUS_OPTIONS.map(s => <option key={s} value={s}>{s}</option>)}
                    </select>
                  </td>
                </tr>
              ))}
              {filtered.length === 0 && (
                <tr>
                  <td colSpan="4" style={{ textAlign: 'center', padding: 60, color: muted }}>
                    <CalendarCheck size={48} style={{ margin: '0 auto 12px', opacity: 0.3 }} />
                    <p>No appointments found.</p>
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </main>
    </div>
  );
};

export default ManageAppointments;
