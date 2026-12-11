import { useState } from 'react';
import { Users, Search } from 'lucide-react';
import { useData } from '../../context/DataContext';
import { useTheme } from '../../context/ThemeContext';
import FloatingMedicalBg from '../../components/patient/dashboard/FloatingMedicalBg';

const ManagePatients = () => {
  const { patients } = useData();
  const { theme } = useTheme();
  const [searchQuery, setSearchQuery] = useState('');
  const dark = theme === 'dark';

  const filteredPatients = (patients || []).filter(p => {
    const q = searchQuery.toLowerCase();
    return (
      (p.name || '').toLowerCase().includes(q) ||
      (p.user?.email || '').toLowerCase().includes(q) ||
      (p.phone || '').toLowerCase().includes(q)
    );
  });

  const muted = dark ? '#64748b' : '#3b82f6';
  const bg = dark ? '#060b18' : '#f5f8ff';
  const textCol = dark ? '#f1f5f9' : '#0f172a';
  const surface = dark ? '#0d1526' : '#ffffff';
  const border = dark ? 'rgba(255,255,255,0.07)' : 'rgba(59,130,246,0.1)';

  return (
    <div style={{ background: bg, minHeight: '100vh', color: textCol, position: 'relative' }}>
      <FloatingMedicalBg />
      <main style={{ flex: 1, padding: '60px 40px', position: 'relative', zIndex: 10 }}>
        <div style={{ marginBottom: 32 }}>
          <p style={{ fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.25em', color: muted, marginBottom: 8 }}>Administration</p>
          <h1 style={{ fontSize: 40, fontWeight: 900, letterSpacing: '-0.03em' }}>Registered Patients</h1>
        </div>

        <div style={{ position: 'relative', maxWidth: 380, marginBottom: 24 }}>
          <Search size={18} style={{ position: 'absolute', left: 16, top: '50%', transform: 'translateY(-50%)', color: muted }} />
          <input
            placeholder="Search by name, email, or phone..."
            value={searchQuery}
            onChange={e => setSearchQuery(e.target.value)}
            style={{ width: '100%', padding: '14px 20px 14px 48px', borderRadius: 16, background: surface, border: `1px solid ${border}`, color: textCol, fontWeight: 600, fontSize: 14, outline: 'none' }}
          />
        </div>

        <div style={{ background: surface, border: `1px solid ${border}`, borderRadius: 32, overflow: 'hidden' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left' }}>
            <thead>
              <tr style={{ borderBottom: `1px solid ${border}` }}>
                <th style={{ padding: '20px 28px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', color: muted }}>Patient</th>
                <th style={{ padding: '20px 28px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', color: muted }}>Email</th>
                <th style={{ padding: '20px 28px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', color: muted }}>Phone</th>
                <th style={{ padding: '20px 28px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', color: muted }}>Age / Gender</th>
              </tr>
            </thead>
            <tbody>
              {filteredPatients.map((p, idx) => (
                <tr key={p.id || idx} style={{ borderBottom: idx < filteredPatients.length - 1 ? `1px solid ${border}` : 'none' }}>
                  <td style={{ padding: '20px 28px', fontWeight: 800 }}>{p.name || p.user?.name || 'Patient'}</td>
                  <td style={{ padding: '20px 28px', color: muted }}>{p.user?.email || '—'}</td>
                  <td style={{ padding: '20px 28px', color: muted }}>{p.phone || '—'}</td>
                  <td style={{ padding: '20px 28px', fontWeight: 600 }}>{p.age ?? '—'} · {p.gender || '—'}</td>
                </tr>
              ))}
              {filteredPatients.length === 0 && (
                <tr>
                  <td colSpan="4" style={{ textAlign: 'center', padding: 60, color: muted }}>
                    <Users size={48} style={{ margin: '0 auto 12px', opacity: 0.3 }} />
                    <p>No patients found.</p>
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

export default ManagePatients;
