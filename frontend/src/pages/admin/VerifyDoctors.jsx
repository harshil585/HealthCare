import { useState } from 'react';
import {
  Check, X, FileText, Shield, AlertCircle, CheckCircle,
  ExternalLink, Plus, Edit2, Power, Calendar, Trash2
} from 'lucide-react';
import { useData } from '../../context/DataContext';
import { useTheme } from '../../context/ThemeContext';
import {
  approveDoctor,
  rejectDoctor,
  activateDoctor,
  deactivateDoctor,
  createDoctorByAdmin,
  updateDoctorProfile,
  getDoctorAvailabilities,
  saveDoctorAvailability,
  deleteDoctorAvailability,
  generateDoctorSlots
} from '../../services/api';
import FloatingMedicalBg from '../../components/patient/dashboard/FloatingMedicalBg';

const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

const VerifyDoctors = () => {
  const { doctors, specializations, hospitals, invalidate } = useData();
  const { theme } = useTheme();
  const [processing, setProcessing] = useState(null);
  const [message, setMessage] = useState({ text: '', type: '' });

  // Add / Edit Doctor Modal
  const [showDoctorModal, setShowDoctorModal] = useState(false);
  const [editingDoctorId, setEditingDoctorId] = useState(null);
  const [doctorForm, setDoctorForm] = useState({
    name: '',
    email: '',
    password: '',
    phone: '',
    specializationName: '',
    hospitalName: '',
    experienceYears: '0',
    licenseNumber: '',
    consultationFee: '500',
    qualification: '',
    languages: 'English',
    biography: '',
    autoApprove: true
  });

  // Schedule Management Modal
  const [scheduleDoctor, setScheduleDoctor] = useState(null);
  const [availabilities, setAvailabilities] = useState([]);
  const [loadingAvail, setLoadingAvail] = useState(false);
  const [shiftForm, setShiftForm] = useState({
    dayOfWeek: 'MONDAY',
    startTime: '09:00',
    endTime: '17:00',
    slotDurationMinutes: 30
  });

  const dark = theme === 'dark';

  const pendingDoctors = (doctors || []).filter(d => d.status === 'PENDING');
  const approvedDoctors = (doctors || []).filter(d => d.status === 'APPROVED');
  const rejectedDoctors = (doctors || []).filter(d => d.status === 'REJECTED');

  const [activeTab, setActiveTab] = useState('pending');
  const [searchQuery, setSearchQuery] = useState('');

  const flash = (text, type = 'success') => {
    setMessage({ text, type });
    setTimeout(() => setMessage({ text: '', type: '' }), 3500);
  };

  const handleApprove = async (doctorId) => {
    setProcessing(doctorId);
    try {
      await approveDoctor(doctorId);
      await invalidate();
      flash('Doctor approved and activated successfully');
    } catch (err) {
      const msg = err.response?.data?.message || err.response?.data || err.message;
      flash(typeof msg === 'string' ? msg : 'Approval failed.', 'error');
    } finally {
      setProcessing(null);
    }
  };

  const handleReject = async (doctorId) => {
    if (!confirm('Reject this doctor application?')) return;
    setProcessing(doctorId);
    try {
      await rejectDoctor(doctorId);
      await invalidate();
      flash('Doctor application rejected');
    } catch (err) {
      flash('Rejection failed: ' + (err.response?.data?.message || err.message), 'error');
    } finally {
      setProcessing(null);
    }
  };

  const handleToggleActive = async (doc) => {
    const id = doc.doctorId || doc.id;
    const currentlyActive = doc.isActive !== false;
    setProcessing(id);
    try {
      if (currentlyActive) {
        await deactivateDoctor(id);
        flash('Doctor deactivated');
      } else {
        await activateDoctor(id);
        flash('Doctor activated');
      }
      await invalidate();
    } catch (err) {
      flash('Failed to update active status: ' + (err.response?.data?.message || err.message), 'error');
    } finally {
      setProcessing(null);
    }
  };

  const openAddDoctor = () => {
    setEditingDoctorId(null);
    setDoctorForm({
      name: '',
      email: '',
      password: '',
      phone: '',
      specializationName: specializations?.[0]?.name || '',
      hospitalName: hospitals?.[0]?.name || '',
      experienceYears: '0',
      licenseNumber: '',
      consultationFee: '500',
      qualification: '',
      languages: 'English',
      biography: '',
      autoApprove: true
    });
    setShowDoctorModal(true);
  };

  const openEditDoctor = (doc) => {
    setEditingDoctorId(doc.doctorId || doc.id);
    setDoctorForm({
      name: doc.user?.name || '',
      email: doc.user?.email || '',
      password: '',
      phone: doc.user?.phone || '',
      specializationName: doc.specialization?.name || '',
      hospitalName: doc.hospital?.name || '',
      experienceYears: String(doc.experienceYears ?? 0),
      licenseNumber: doc.licenseNumber || '',
      consultationFee: doc.consultationFee != null ? String(doc.consultationFee) : '',
      qualification: doc.qualification || '',
      languages: doc.languages || '',
      biography: doc.biography || '',
      autoApprove: true
    });
    setShowDoctorModal(true);
  };

  const handleSaveDoctor = async (e) => {
    e.preventDefault();
    setProcessing('modal');
    try {
      if (editingDoctorId) {
        await updateDoctorProfile(editingDoctorId, {
          name: doctorForm.name,
          phone: doctorForm.phone,
          specializationName: doctorForm.specializationName,
          hospitalName: doctorForm.hospitalName,
          experienceYears: parseInt(doctorForm.experienceYears, 10) || 0,
          consultationFee: doctorForm.consultationFee !== '' ? parseInt(doctorForm.consultationFee, 10) : null,
          qualification: doctorForm.qualification,
          languages: doctorForm.languages,
          biography: doctorForm.biography
        });
        flash('Doctor updated successfully');
      } else {
        await createDoctorByAdmin({
          ...doctorForm,
          experienceYears: parseInt(doctorForm.experienceYears, 10) || 0,
          consultationFee: doctorForm.consultationFee !== '' ? parseInt(doctorForm.consultationFee, 10) : 500
        });
        flash('Doctor created successfully');
      }
      await invalidate();
      setShowDoctorModal(false);
    } catch (err) {
      flash(err.response?.data?.message || 'Failed to save doctor.', 'error');
    } finally {
      setProcessing(null);
    }
  };

  const openScheduleModal = async (doc) => {
    const id = doc.doctorId || doc.id;
    setScheduleDoctor(doc);
    setLoadingAvail(true);
    try {
      const list = await getDoctorAvailabilities(id);
      setAvailabilities(list || []);
    } catch (err) {
      flash(err.response?.data?.message || 'Failed to load doctor schedule.', 'error');
      setAvailabilities([]);
    } finally {
      setLoadingAvail(false);
    }
  };

  const handleSaveShift = async (e) => {
    e.preventDefault();
    if (!scheduleDoctor) return;
    const id = scheduleDoctor.doctorId || scheduleDoctor.id;
    try {
      await saveDoctorAvailability(id, {
        dayOfWeek: shiftForm.dayOfWeek,
        startTime: shiftForm.startTime.length === 5 ? `${shiftForm.startTime}:00` : shiftForm.startTime,
        endTime: shiftForm.endTime.length === 5 ? `${shiftForm.endTime}:00` : shiftForm.endTime,
        slotDurationMinutes: parseInt(shiftForm.slotDurationMinutes, 10),
        isActive: true
      });
      await generateDoctorSlots(id, 14);
      const list = await getDoctorAvailabilities(id);
      setAvailabilities(list || []);
      flash('Schedule updated and 14-day slots generated');
    } catch (err) {
      flash(err.response?.data?.message || 'Failed to update schedule.', 'error');
    }
  };

  const handleDeleteShift = async (availId) => {
    if (!scheduleDoctor) return;
    const id = scheduleDoctor.doctorId || scheduleDoctor.id;
    try {
      await deleteDoctorAvailability(availId);
      const list = await getDoctorAvailabilities(id);
      setAvailabilities(list || []);
      flash('Shift removed');
    } catch (err) {
      flash(err.response?.data?.message || 'Failed to remove shift.', 'error');
    }
  };

  const tabs = [
    { key: 'pending', label: `Pending (${pendingDoctors.length})` },
    { key: 'approved', label: `Approved (${approvedDoctors.length})` },
    { key: 'rejected', label: `Rejected (${rejectedDoctors.length})` },
  ];

  const displayDoctors = activeTab === 'pending' ? pendingDoctors : activeTab === 'approved' ? approvedDoctors : rejectedDoctors;

  const filteredDoctors = displayDoctors.filter(doc => {
    const name = (doc.user?.name || '').toLowerCase();
    const email = (doc.user?.email || '').toLowerCase();
    const spec = (doc.specialization?.name || '').toLowerCase();
    const query = searchQuery.toLowerCase();
    return name.includes(query) || email.includes(query) || spec.includes(query);
  });

  const muted = dark ? '#64748b' : '#3b82f6';
  const bg = dark ? '#060b18' : '#f0f6ff';
  const textCol = dark ? '#f1f5f9' : '#0f1e36';
  const surface = dark ? '#0d1526' : '#ffffff';
  const border = dark ? 'rgba(255,255,255,0.07)' : 'rgba(59,130,246,0.1)';
  const accent = '#3b82f6';

  return (
    <div style={{ background: bg, minHeight: '100vh', color: textCol, position: 'relative' }}>
      <FloatingMedicalBg />

      <main style={{ flex: 1, padding: '60px 40px', position: 'relative', zIndex: 10 }}>
        {message.text && (
          <div
            style={{
              position: 'fixed', top: 30, right: 30, zIndex: 200,
              padding: '16px 24px', borderRadius: 16, fontWeight: 700,
              display: 'flex', alignItems: 'center', gap: 10, boxShadow: '0 20px 50px rgba(0,0,0,0.1)',
              background: message.type === 'success' ? 'rgba(34,197,94,0.12)' : 'rgba(239,68,68,0.12)',
              color: message.type === 'success' ? '#22c55e' : '#ef4444',
              border: `1px solid ${message.type === 'success' ? 'rgba(34,197,94,0.2)' : 'rgba(239,68,68,0.2)'}`
            }}
          >
            {message.type === 'success' ? <CheckCircle size={18} /> : <AlertCircle size={18} />} {message.text}
          </div>
        )}

        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 40, flexWrap: 'wrap', gap: 16 }}>
          <div>
            <p style={{ fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.25em', color: muted, marginBottom: 8 }}>Administration</p>
            <h1 style={{ fontSize: 40, fontWeight: 900, letterSpacing: '-0.03em' }}>Manage & Verify Doctors</h1>
          </div>
          <button
            onClick={openAddDoctor}
            style={{
              background: accent, color: '#fff', padding: '14px 28px', borderRadius: 16, border: 'none',
              fontWeight: 800, fontSize: 14, display: 'flex', alignItems: 'center', gap: 10, cursor: 'pointer'
            }}
          >
            <Plus size={18} /> Add Doctor
          </button>
        </div>

        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 20, marginBottom: 30 }}>
          <div style={{ display: 'flex', gap: 12 }}>
            {tabs.map(tab => (
              <button
                key={tab.key}
                onClick={() => setActiveTab(tab.key)}
                style={{
                  padding: '14px 28px', borderRadius: 16,
                  fontWeight: 800, fontSize: 14, cursor: 'pointer', transition: 'all 0.2s',
                  background: activeTab === tab.key ? accent : (dark ? 'rgba(255,255,255,0.03)' : '#ffffff'),
                  color: activeTab === tab.key ? '#fff' : (dark ? '#94a3b8' : '#475569'),
                  boxShadow: activeTab === tab.key ? `0 8px 20px ${accent}25` : 'none',
                  border: activeTab === tab.key ? 'none' : `1px solid ${border}`
                }}
              >
                {tab.label}
              </button>
            ))}
          </div>

          <div style={{ position: 'relative', width: '100%', maxWidth: 360 }}>
            <input
              placeholder="Search by name, spec or email..."
              value={searchQuery}
              onChange={e => setSearchQuery(e.target.value)}
              style={{
                width: '100%', padding: '14px 20px', paddingLeft: 48, borderRadius: 16,
                background: surface, border: `1px solid ${border}`, color: textCol, fontWeight: 600, fontSize: 14, outline: 'none'
              }}
            />
            <span style={{ position: 'absolute', left: 16, top: '50%', transform: 'translateY(-50%)', color: muted, opacity: 0.7 }}>
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"><circle cx="11" cy="11" r="8"></circle><line x1="21" y1="21" x2="16.65" y2="16.65"></line></svg>
            </span>
          </div>
        </div>

        <div style={{ background: surface, border: `1px solid ${border}`, borderRadius: 32, overflow: 'hidden', boxShadow: '0 20px 40px rgba(0,0,0,0.02)' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left' }}>
            <thead>
              <tr style={{ background: dark ? 'rgba(255,255,255,0.01)' : 'rgba(59,130,246,0.02)', borderBottom: `1px solid ${border}` }}>
                <th style={{ padding: '20px 32px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.15em', color: muted }}>Doctor Details</th>
                <th style={{ padding: '20px 32px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.15em', color: muted }}>Specialization</th>
                <th style={{ padding: '20px 32px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.15em', color: muted }}>Experience</th>
                <th style={{ padding: '20px 32px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.15em', color: muted }}>Documents / State</th>
                <th style={{ padding: '20px 32px', fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.15em', color: muted, textAlign: 'right' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredDoctors.map((doc, index) => {
                const id = doc.doctorId || doc.id;
                const isProcessing = processing === id;
                const isActive = doc.isActive !== false;
                return (
                  <tr key={id} style={{ borderBottom: index < filteredDoctors.length - 1 ? `1px solid ${border}` : 'none' }}>
                    <td style={{ padding: '24px 32px', display: 'flex', alignItems: 'center', gap: 16 }}>
                      <div style={{ width: 44, height: 44, borderRadius: 12, background: 'rgba(245,158,11,0.1)', color: '#f59e0b', display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 900, fontSize: 15 }}>
                        {(doc.user?.name || 'DR').substring(0, 2).toUpperCase()}
                      </div>
                      <div>
                        <span style={{ fontWeight: 800, fontSize: 16, display: 'block' }}>{doc.user?.name || 'New Doctor'}</span>
                        <span style={{ fontSize: 12, color: dark ? '#64748b' : '#94a3b8' }}>{doc.user?.email || ''}</span>
                      </div>
                    </td>
                    <td style={{ padding: '24px 32px', color: dark ? '#94a3b8' : '#475569', fontWeight: 600 }}>{doc.specialization?.name || 'Not set'}</td>
                    <td style={{ padding: '24px 32px', color: dark ? '#94a3b8' : '#475569', fontWeight: 600 }}>{doc.experienceYears || 0} yrs</td>
                    <td style={{ padding: '24px 32px' }}>
                      <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                        {doc.documentUrl ? (
                          <a href={doc.documentUrl} target="_blank" rel="noopener noreferrer" style={{ color: accent, display: 'flex', alignItems: 'center', gap: 8, fontSize: 13, fontWeight: 800, textDecoration: 'none' }}>
                            <FileText size={14} /> View Document <ExternalLink size={12} />
                          </a>
                        ) : (
                          <span style={{ color: '#ef4444', fontSize: 13, fontWeight: 800 }}>No document URL</span>
                        )}
                        <span style={{ fontSize: 11, fontWeight: 800, color: isActive ? '#22c55e' : '#ef4444' }}>
                          {isActive ? 'ACTIVE' : 'DEACTIVATED'}
                        </span>
                      </div>
                    </td>
                    <td style={{ padding: '24px 32px', textAlign: 'right' }}>
                      <div style={{ display: 'inline-flex', gap: 8, flexWrap: 'wrap', justifyContent: 'flex-end' }}>
                        <button
                          onClick={() => openEditDoctor(doc)}
                          style={{ padding: '10px 14px', background: 'rgba(59,130,246,0.1)', color: accent, borderRadius: 10, border: 'none', fontWeight: 800, fontSize: 12, cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 6 }}
                          title="Edit Doctor"
                        >
                          <Edit2 size={14} /> Edit
                        </button>
                        {activeTab === 'approved' && (
                          <>
                            <button
                              onClick={() => openScheduleModal(doc)}
                              style={{ padding: '10px 14px', background: 'rgba(139,92,246,0.1)', color: '#8b5cf6', borderRadius: 10, border: 'none', fontWeight: 800, fontSize: 12, cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 6 }}
                            >
                              <Calendar size={14} /> Schedule
                            </button>
                            <button
                              onClick={() => handleToggleActive(doc)}
                              disabled={isProcessing}
                              style={{
                                padding: '10px 14px',
                                background: isActive ? 'rgba(239,68,68,0.1)' : 'rgba(34,197,94,0.1)',
                                color: isActive ? '#ef4444' : '#22c55e',
                                borderRadius: 10, border: 'none', fontWeight: 800, fontSize: 12, cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 6
                              }}
                            >
                              <Power size={14} /> {isActive ? 'Deactivate' : 'Activate'}
                            </button>
                          </>
                        )}
                        {activeTab === 'pending' && (
                          <>
                            <button
                              onClick={() => handleApprove(id)}
                              disabled={isProcessing}
                              style={{ background: 'rgba(34,197,94,0.1)', color: '#22c55e', padding: '10px 16px', borderRadius: 10, border: 'none', fontWeight: 800, fontSize: 13, display: 'flex', alignItems: 'center', gap: 6, cursor: 'pointer' }}
                            >
                              <Check size={14} /> {isProcessing ? '...' : 'Approve'}
                            </button>
                            <button
                              onClick={() => handleReject(id)}
                              disabled={isProcessing}
                              style={{ background: 'rgba(239,68,68,0.1)', color: '#ef4444', padding: '10px 16px', borderRadius: 10, border: 'none', fontWeight: 800, fontSize: 13, display: 'flex', alignItems: 'center', gap: 6, cursor: 'pointer' }}
                            >
                              <X size={14} /> Reject
                            </button>
                          </>
                        )}
                        {activeTab === 'rejected' && (
                          <button
                            onClick={() => handleApprove(id)}
                            disabled={isProcessing}
                            style={{ background: 'rgba(34,197,94,0.1)', color: '#22c55e', padding: '10px 16px', borderRadius: 10, border: 'none', fontWeight: 800, fontSize: 12, cursor: 'pointer' }}
                          >
                            Re-Approve
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                );
              })}
              {filteredDoctors.length === 0 && (
                <tr>
                  <td colSpan="5" style={{ textAlign: 'center', padding: '60px 0', color: muted }}>
                    <Shield size={48} style={{ margin: '0 auto 16px', opacity: 0.3 }} />
                    <p style={{ fontWeight: 600 }}>No doctors found in this view.</p>
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </main>

      {/* Add/Edit Doctor Modal */}
      {showDoctorModal && (
        <div style={{ position: 'fixed', inset: 0, background: 'rgba(0,0,0,0.5)', backdropFilter: 'blur(8px)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 150, padding: 20 }}>
          <form onSubmit={handleSaveDoctor} style={{ background: surface, border: `1px solid ${border}`, borderRadius: 32, padding: 36, maxWidth: 640, width: '100%', maxHeight: '90vh', overflowY: 'auto' }}>
            <h2 style={{ fontSize: 24, fontWeight: 900, marginBottom: 20 }}>{editingDoctorId ? 'Edit Doctor' : 'Add New Doctor'}</h2>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16, marginBottom: 20 }}>
              <div>
                <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Full Name *</label>
                <input required value={doctorForm.name} onChange={e => setDoctorForm({ ...doctorForm, name: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
              </div>
              {!editingDoctorId && (
                <>
                  <div>
                    <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Email *</label>
                    <input required type="email" value={doctorForm.email} onChange={e => setDoctorForm({ ...doctorForm, email: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
                  </div>
                  <div>
                    <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Initial Password *</label>
                    <input required type="password" minLength={6} value={doctorForm.password} onChange={e => setDoctorForm({ ...doctorForm, password: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
                  </div>
                </>
              )}
              <div>
                <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Phone</label>
                <input value={doctorForm.phone} onChange={e => setDoctorForm({ ...doctorForm, phone: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
              </div>
              <div>
                <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Specialization *</label>
                <input required list="spec-options" value={doctorForm.specializationName} onChange={e => setDoctorForm({ ...doctorForm, specializationName: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
                <datalist id="spec-options">
                  {(specializations || []).map(s => <option key={s.specializationId} value={s.name} />)}
                </datalist>
              </div>
              <div>
                <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Hospital *</label>
                <input required list="hosp-options" value={doctorForm.hospitalName} onChange={e => setDoctorForm({ ...doctorForm, hospitalName: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
                <datalist id="hosp-options">
                  {(hospitals || []).map(h => <option key={h.hospitalId} value={h.name} />)}
                </datalist>
              </div>
              <div>
                <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Experience (Years)</label>
                <input type="number" min={0} value={doctorForm.experienceYears} onChange={e => setDoctorForm({ ...doctorForm, experienceYears: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
              </div>
              <div>
                <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Consultation Fee</label>
                <input type="number" min={0} value={doctorForm.consultationFee} onChange={e => setDoctorForm({ ...doctorForm, consultationFee: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
              </div>
              {!editingDoctorId && (
                <div>
                  <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>License Number</label>
                  <input value={doctorForm.licenseNumber} onChange={e => setDoctorForm({ ...doctorForm, licenseNumber: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
                </div>
              )}
              <div>
                <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Qualification</label>
                <input value={doctorForm.qualification} onChange={e => setDoctorForm({ ...doctorForm, qualification: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
              </div>
              <div style={{ gridColumn: 'span 2' }}>
                <label style={{ fontSize: 11, fontWeight: 800, color: muted, display: 'block', marginBottom: 6 }}>Biography</label>
                <textarea value={doctorForm.biography} onChange={e => setDoctorForm({ ...doctorForm, biography: e.target.value })} style={{ width: '100%', padding: 12, borderRadius: 12, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol, minHeight: 80 }} />
              </div>
            </div>
            <div style={{ display: 'flex', gap: 12 }}>
              <button type="button" onClick={() => setShowDoctorModal(false)} style={{ flex: 1, padding: 14, borderRadius: 12, border: 'none', background: 'rgba(239,68,68,0.1)', color: '#ef4444', fontWeight: 800, cursor: 'pointer' }}>Cancel</button>
              <button type="submit" disabled={processing === 'modal'} style={{ flex: 1, padding: 14, borderRadius: 12, border: 'none', background: accent, color: '#fff', fontWeight: 800, cursor: 'pointer' }}>
                {processing === 'modal' ? 'Saving...' : 'Save Doctor'}
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Admin Doctor Schedule Modal */}
      {scheduleDoctor && (
        <div style={{ position: 'fixed', inset: 0, background: 'rgba(0,0,0,0.5)', backdropFilter: 'blur(8px)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 150, padding: 20 }}>
          <div style={{ background: surface, border: `1px solid ${border}`, borderRadius: 32, padding: 36, maxWidth: 600, width: '100%', maxHeight: '90vh', overflowY: 'auto' }}>
            <h2 style={{ fontSize: 22, fontWeight: 900, marginBottom: 6 }}>Schedule: {scheduleDoctor.user?.name}</h2>
            <p style={{ color: muted, fontSize: 13, marginBottom: 20 }}>Configure recurring weekly shifts and generate 14-day booking slots.</p>

            <form onSubmit={handleSaveShift} style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 10, marginBottom: 24 }}>
              <select value={shiftForm.dayOfWeek} onChange={e => setShiftForm({ ...shiftForm, dayOfWeek: e.target.value })} style={{ padding: 10, borderRadius: 10, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }}>
                {DAYS.map(d => <option key={d} value={d}>{d}</option>)}
              </select>
              <input type="time" value={shiftForm.startTime} onChange={e => setShiftForm({ ...shiftForm, startTime: e.target.value })} style={{ padding: 10, borderRadius: 10, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
              <input type="time" value={shiftForm.endTime} onChange={e => setShiftForm({ ...shiftForm, endTime: e.target.value })} style={{ padding: 10, borderRadius: 10, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }} />
              <select value={shiftForm.slotDurationMinutes} onChange={e => setShiftForm({ ...shiftForm, slotDurationMinutes: e.target.value })} style={{ padding: 10, borderRadius: 10, border: `1px solid ${border}`, background: dark ? '#0a0f1d' : '#f8fafc', color: textCol }}>
                <option value={15}>15m</option>
                <option value={30}>30m</option>
                <option value={45}>45m</option>
                <option value={60}>60m</option>
              </select>
              <button type="submit" style={{ gridColumn: 'span 4', padding: 12, borderRadius: 12, border: 'none', background: accent, color: '#fff', fontWeight: 800, cursor: 'pointer' }}>
                Save Shift & Generate Slots
              </button>
            </form>

            <h3 style={{ fontSize: 14, fontWeight: 800, marginBottom: 12 }}>Active Weekly Shifts</h3>
            {loadingAvail ? (
              <p style={{ color: muted }}>Loading...</p>
            ) : availabilities.length > 0 ? (
              <div style={{ display: 'grid', gap: 10, marginBottom: 24 }}>
                {availabilities.map(av => (
                  <div key={av.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '12px 16px', borderRadius: 12, border: `1px solid ${border}` }}>
                    <span style={{ fontWeight: 700, fontSize: 13 }}>{av.dayOfWeek}: {av.startTime?.substring(0, 5)} - {av.endTime?.substring(0, 5)} ({av.slotDurationMinutes}m)</span>
                    <button onClick={() => handleDeleteShift(av.id)} style={{ background: 'rgba(239,68,68,0.1)', color: '#ef4444', border: 'none', borderRadius: 8, padding: 6, cursor: 'pointer' }}>
                      <Trash2 size={14} />
                    </button>
                  </div>
                ))}
              </div>
            ) : (
              <p style={{ color: muted, fontSize: 13, marginBottom: 24 }}>No shifts configured yet.</p>
            )}

            <button onClick={() => setScheduleDoctor(null)} style={{ width: '100%', padding: 12, borderRadius: 12, border: 'none', background: 'rgba(148,163,184,0.15)', color: textCol, fontWeight: 800, cursor: 'pointer' }}>Close</button>
          </div>
        </div>
      )}
    </div>
  );
};

export default VerifyDoctors;
