import { useState } from 'react';
import { motion } from 'framer-motion';
import { 
  Clock, ChevronRight, 
  Search, Calendar, Activity,
  CheckCircle2, AlertCircle, RefreshCw, Star
} from 'lucide-react';
import { useTheme } from '../../context/ThemeContext';
import { useData } from '../../context/DataContext';
import { cancelAppointment, addReview, getAvailableSlots, rescheduleAppointment } from '../../services/api';
import FloatingMedicalBg from '../../components/patient/dashboard/FloatingMedicalBg';

const FadeUp = ({ children, delay = 0 }) => {
  const MotionDiv = motion.div;
  return (
    <MotionDiv
      initial={{ opacity: 0, y: 30 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true }}
      transition={{ duration: 0.8, delay, ease: [0.22, 1, 0.36, 1] }}
    >
      {children}
    </MotionDiv>
  );
};

const SectionTitle = ({ text, muted }) => (
  <div className="mb-12 text-center">
    <p className="text-[13px] font-black uppercase tracking-[0.6em] mb-4" style={{ color: muted }}>
      {text}
    </p>
    <div className="w-12 h-1 bg-[#2563eb] mx-auto rounded-full" />
  </div>
);

const MyAppointments = () => {
  const [activeTab, setActiveTab] = useState('Active');
  const { theme } = useTheme();
  const { appointments, loading, invalidate, patient } = useData();
  const dark = theme === 'dark';

  const [reviewDoctorId, setReviewDoctorId] = useState(null);
  const [reviewDoctorName, setReviewDoctorName] = useState('');
  const [rating, setRating] = useState(5);
  const [reviewText, setReviewText] = useState('');
  const [submittingReview, setSubmittingReview] = useState(false);
  const [reviewSuccess, setReviewSuccess] = useState(false);
  const [reviewError, setReviewError] = useState('');
  const [actionError, setActionError] = useState('');
  const [reportAppt, setReportAppt] = useState(null);
  const [rescheduleAppt, setRescheduleAppt] = useState(null);
  const [rescheduleSlots, setRescheduleSlots] = useState([]);
  const [loadingRescheduleSlots, setLoadingRescheduleSlots] = useState(false);
  const [selectedNewSlotId, setSelectedNewSlotId] = useState(null);
  const [rescheduling, setRescheduling] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');

  const mappedAppts = (appointments || []).map(a => ({
    id: a.appointmentId || a.id,
    doctorId: a.doctor?.doctorId || a.doctor?.id,
    doctorName: a.doctor?.user?.name || "Dr. Practitioner",
    specialization: a.doctor?.specialization?.name || "General Care",
    hospital: a.doctor?.hospital?.name || "HealthCare+ Center",
    date: a.slot?.slotDate || "TBD",
    time: a.slot?.startTime || "TBD",
    status: a.status,
    type: a.slot?.startTime ? 'Video Session' : 'In-Clinic Checkup',
    avatar: a.doctor?.user?.name ? a.doctor.user.name.substring(0, 2).toUpperCase() : "DR",
    meetingUrl: a.meetingUrl,
    summary: a.summary
  })).filter(a => {
    if (!searchQuery) return true;
    const q = searchQuery.toLowerCase();
    return a.doctorName.toLowerCase().includes(q) || 
           a.specialization.toLowerCase().includes(q) || 
           a.hospital.toLowerCase().includes(q) || 
           a.date.includes(q);
  });

  const handleCancel = async (id) => {
    setActionError('');
    try {
      await cancelAppointment(id);
      await invalidate(); // Refresh all data globally
    } catch (error) {
      console.error("Failed to cancel appointment:", error);
      setActionError(error.response?.data?.message || 'Failed to cancel appointment.');
    }
  };

  const openRescheduleModal = async (app) => {
    setActionError('');
    setRescheduleAppt(app);
    setSelectedNewSlotId(null);
    setLoadingRescheduleSlots(true);
    try {
      const slots = await getAvailableSlots(app.doctorId);
      setRescheduleSlots(slots || []);
    } catch (err) {
      setActionError(err.response?.data?.message || 'Failed to load available slots for rescheduling.');
      setRescheduleSlots([]);
    } finally {
      setLoadingRescheduleSlots(false);
    }
  };

  const handleConfirmReschedule = async () => {
    if (!rescheduleAppt || !selectedNewSlotId) return;
    setRescheduling(true);
    setActionError('');
    try {
      await rescheduleAppointment(rescheduleAppt.id, selectedNewSlotId);
      await invalidate();
      setRescheduleAppt(null);
    } catch (err) {
      setActionError(err.response?.data?.message || 'Failed to reschedule appointment.');
    } finally {
      setRescheduling(false);
    }
  };

  const tabs = ['Active', 'History', 'Cancelled'];
  const filteredAppointments = mappedAppts.filter(app => {
    if (activeTab === 'Active') return app.status === 'BOOKED';
    if (activeTab === 'History') return app.status === 'COMPLETED' || app.status === 'NO_SHOW';
    return app.status === 'CANCELLED';
  });

  const muted = dark ? "#64748b" : "#94a3b8";
  const bg = dark ? "#060b18" : "#f0f5ff";
  const textCol = dark ? "#f1f5f9" : "#0f172a";
  const surface = dark ? "#0d1526" : "#ffffff";
  const border = dark ? "rgba(255,255,255,0.07)" : "rgba(37,99,235,0.1)";

  // 1. Adaptive Call Window Helper
  const getMeetingStatus = (dateStr, startTimeStr) => {
    if (!dateStr || !startTimeStr) return { active: false, label: 'TBD' };

    const [year, month, day] = dateStr.split('-').map(Number);
    const [hours, minutes] = startTimeStr.split(':').map(Number);

    const meetingStartTime = new Date(year, month - 1, day, hours, minutes, 0);
    const now = new Date();

    const startThreshold = new Date(meetingStartTime.getTime() - 10 * 60 * 1000); // 10m before
    const endThreshold = new Date(meetingStartTime.getTime() + 45 * 60 * 1000); // slot length 30m + 15m buffer

    if (now < startThreshold) {
      const diffMs = startThreshold.getTime() - now.getTime();
      const diffMins = Math.ceil(diffMs / (60 * 1000));
      return { active: false, label: `Opens in ${diffMins}m` };
    } else if (now > endThreshold) {
      return { active: false, label: 'Room Closed' };
    } else {
      return { active: true, label: 'Join Room' };
    }
  };

  // 2. Late Cancellation Lock Helper (within 2h)
  const isCancelLocked = (dateStr, startTimeStr) => {
    if (!dateStr || !startTimeStr) return false;
    const [year, month, day] = dateStr.split('-').map(Number);
    const [hours, minutes] = startTimeStr.split(':').map(Number);

    const meetingStartTime = new Date(year, month - 1, day, hours, minutes, 0);
    const now = new Date();

    const lockThreshold = new Date(meetingStartTime.getTime() - 2 * 60 * 60 * 1000);
    return now > lockThreshold;
  };

  // 3. Doctor Late Alert Helper
  const isDoctorLate = (dateStr, startTimeStr) => {
    if (!dateStr || !startTimeStr) return false;
    const [year, month, day] = dateStr.split('-').map(Number);
    const [hours, minutes] = startTimeStr.split(':').map(Number);

    const meetingStartTime = new Date(year, month - 1, day, hours, minutes, 0);
    const now = new Date();

    // If meeting started more than 5 minutes ago
    const lateThreshold = new Date(meetingStartTime.getTime() + 5 * 60 * 1000);
    const endThreshold = new Date(meetingStartTime.getTime() + 45 * 60 * 1000);

    return now > lateThreshold && now < endThreshold;
  };

  return (
    <div style={{ background: bg, minHeight: "100vh", color: textCol, position: 'relative' }}>
      <FloatingMedicalBg />

      <main style={{ flex: 1, paddingBottom: 200, position: 'relative', zIndex: 10 }}>
        {/* Top Header Bar */}
        <div style={{ height: 100, display: "flex", alignItems: "center", padding: "0 60px", background: "rgba(6,11,24,0.05)", backdropFilter: "blur(20px)", borderBottom: `1px solid ${border}`, position: "sticky", top: 0, zIndex: 40 }}>
          <div className="flex-1 relative max-w-md">
            <Search size={20} className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400" />
            <input placeholder="Filter your activity..." value={searchQuery} onChange={(e) => setSearchQuery(e.target.value)} style={{ width: "100%", height: 52, paddingLeft: 56, background: surface, border: `1px solid ${border}`, borderRadius: 16, color: textCol, fontSize: '15px', outline: 'none' }} />
          </div>
        </div>

        {/* Sequential Content Flow */}
        <div style={{ maxWidth: 1100, margin: "0 auto", padding: "100px 20px" }}>
          
          {/* 1. Hero Activity Section */}
          <FadeUp delay={0}>
            <div style={{ marginBottom: 400, background: "linear-gradient(135deg, #1e3a8a 0%, #2563eb 50%, #0891b2 100%)", borderRadius: 48, padding: "100px 80px", color: "#fff", textAlign: "center", position: "relative", overflow: "hidden" }}>
              <div style={{ position: "absolute", top: -100, right: -100, width: 400, height: 400, background: "rgba(255,255,255,0.05)", borderRadius: "50%" }} />
              <p style={{ textTransform: 'uppercase', letterSpacing: '0.4em', fontWeight: 900, fontSize: 13, marginBottom: 20, opacity: 0.8 }}>Activity Portal</p>
              <h1 style={{ fontSize: 84, fontWeight: 900, lineHeight: 0.9, marginBottom: 48, letterSpacing: "-0.04em" }}>
                Your Medical <br/> <span style={{ color: "#7dd3fc" }}>History.</span>
              </h1>
              
              <div style={{ display: "flex", gap: 15, justifyContent: "center" }}>
                {tabs.map(tab => (
                  <button 
                    key={tab}
                    onClick={() => setActiveTab(tab)}
                    style={{ 
                      padding: "16px 36px", 
                      background: activeTab === tab ? "#fff" : "rgba(255,255,255,0.1)", 
                      color: activeTab === tab ? "#2563eb" : "#fff", 
                      borderRadius: 18, 
                      fontWeight: 800, 
                      fontSize: 14, 
                      border: "none",
                      cursor: 'pointer',
                      transition: 'all 0.3s ease'
                    }}
                  >
                    {tab}
                  </button>
                ))}
              </div>
            </div>
          </FadeUp>

          {/* 2. List Section */}
          <FadeUp delay={0.2}>
            <div style={{ marginBottom: 400 }}>
              <SectionTitle text={`${activeTab} Sessions`} muted={muted} />
              {actionError && (
                <div style={{ marginBottom: 24, padding: '16px 24px', borderRadius: 16, background: 'rgba(239,68,68,0.1)', color: '#ef4444', fontWeight: 700, display: 'flex', alignItems: 'center', gap: 10 }}>
                  <AlertCircle size={18} /> {actionError}
                </div>
              )}
              <div style={{ display: "grid", gap: 30 }}>
                {loading ? (
                  <div style={{ textAlign: 'center', padding: '100px 0' }}>
                    <RefreshCw size={40} className="animate-spin" style={{ margin: '0 auto 20px', color: '#2563eb' }} />
                    <p style={{ color: muted }}>Retrieving appointments from central ledger...</p>
                  </div>
                ) : filteredAppointments.length > 0 ? filteredAppointments.map((app) => (
                  <div key={app.id} style={{ background: surface, border: `1px solid ${border}`, borderRadius: 40, padding: "40px", display: "flex", alignItems: "center", gap: 30 }}>
                    <div style={{ width: 80, height: 80, background: "#2563eb", borderRadius: 24, display: "flex", alignItems: "center", justifyContent: "center", color: "#fff", fontSize: 28, fontWeight: 900 }}>{app.avatar}</div>
                    <div style={{ flex: 1 }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 10 }}>
                        <h3 style={{ fontSize: 28, fontWeight: 900 }}>{app.doctorName}</h3>
                        <div style={{ padding: "8px 16px", background: "rgba(37,99,235,0.1)", color: "#2563eb", borderRadius: 10, fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.1em' }}>{app.type}</div>
                      </div>
                      <p style={{ color: muted, fontSize: 17, marginBottom: 20 }}>{app.specialization} · {app.hospital}</p>
                      <div style={{ display: "flex", gap: 24 }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: muted, fontSize: 14, fontWeight: 700 }}>
                          <Calendar size={18} /> {app.date}
                        </div>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: muted, fontSize: 14, fontWeight: 700 }}>
                          <Clock size={18} /> {app.time}
                        </div>
                      </div>

                      {app.status === 'COMPLETED' && (
                        <div style={{ padding: '16px', background: dark ? 'rgba(255,255,255,0.03)' : '#f8fafc', borderRadius: 16, border: `1px solid ${border}`, marginTop: 20 }}>
                          <p style={{ fontSize: 11, fontWeight: 900, textTransform: 'uppercase', letterSpacing: '0.05em', color: '#10b981', marginBottom: 6 }}>Consultation Summary & Prescription</p>
                          {app.summary ? (
                            <p style={{ fontSize: 14, lineHeight: 1.5, color: textCol, margin: 0 }}>{app.summary}</p>
                          ) : (
                            <p style={{ fontSize: 14, lineHeight: 1.5, color: '#f59e0b', margin: 0, fontWeight: 700 }}>⏳ Awaiting doctor's summary and prescription sign-off</p>
                          )}
                        </div>
                      )}

                      {app.status === 'BOOKED' && isDoctorLate(app.date, app.time) && (
                        <div style={{ padding: '12px 16px', background: 'rgba(245,158,11,0.08)', borderRadius: 12, border: `1px solid ${border}`, marginTop: 15, display: 'flex', alignItems: 'center', gap: 8, color: '#f59e0b', fontSize: 13, fontWeight: 700 }}>
                          <AlertCircle size={16} />
                          <span>Dr. is running a few minutes late, please stay connected</span>
                        </div>
                      )}
                    </div>
                    <div style={{ display: 'flex', gap: 15 }}>
                      {app.status === 'BOOKED' && (
                        <>
                          {isCancelLocked(app.date, app.time) ? (
                            <button 
                              onClick={() => alert("Emergency Cancellation: Cancellations/reschedules within 2 hours of the start time must be requested by emailing support@healthcareplus.com.")} 
                              style={{ padding: "18px 24px", background: "rgba(148, 163, 184, 0.1)", color: muted, borderRadius: 16, border: "none", fontWeight: 800, cursor: 'not-allowed' }}
                            >
                              Cancel Locked
                            </button>
                          ) : (
                            <>
                              <button onClick={() => openRescheduleModal(app)} style={{ padding: "18px 24px", background: "rgba(37,99,235,0.1)", color: "#2563eb", borderRadius: 16, border: "none", fontWeight: 800, cursor: 'pointer' }}>Reschedule</button>
                              <button onClick={() => handleCancel(app.id)} style={{ padding: "18px 24px", background: "rgba(239,68,68,0.1)", color: "#ef4444", borderRadius: 16, border: "none", fontWeight: 800, cursor: 'pointer' }}>Cancel</button>
                            </>
                          )}

                          {app.meetingUrl ? (() => {
                            const meetingStatus = getMeetingStatus(app.date, app.time);
                            return meetingStatus.active ? (
                              <a 
                                href={app.meetingUrl}
                                target="_blank"
                                rel="noopener noreferrer"
                                style={{ 
                                  padding: "18px 36px", 
                                  background: "#2563eb", 
                                  color: "#fff", 
                                  borderRadius: 16, 
                                  fontWeight: 800, 
                                  display: 'flex', 
                                  alignItems: 'center', 
                                  gap: 10,
                                  textDecoration: 'none'
                                }}
                              >
                                Join Room <ChevronRight size={18} />
                              </a>
                            ) : (
                              <button 
                                disabled 
                                style={{ 
                                  padding: "18px 36px", 
                                  background: "rgba(148, 163, 184, 0.1)", 
                                  color: muted, 
                                  borderRadius: 16, 
                                  fontWeight: 800, 
                                  border: "none",
                                  cursor: "not-allowed",
                                  display: 'flex',
                                  alignItems: 'center',
                                  gap: 10
                                }}
                              >
                                <Clock size={16} /> {meetingStatus.label}
                              </button>
                            );
                          })() : (
                            <span style={{ fontSize: 13, fontWeight: 700, color: muted, display: 'flex', alignItems: 'center' }}>In-Clinic Visit</span>
                          )}
                        </>
                      )}
                      {app.status === 'COMPLETED' && (
                        <div style={{ display: 'flex', gap: 12 }}>
                          <button 
                            onClick={() => {
                              setReviewDoctorId(app.doctorId);
                              setReviewDoctorName(app.doctorName);
                            }}
                            style={{ padding: "18px 24px", background: "rgba(245,158,11,0.1)", color: "#f59e0b", borderRadius: 16, border: "none", fontWeight: 800, cursor: 'pointer' }}
                          >
                            Write Review
                          </button>
                          <button onClick={() => setReportAppt(app)} style={{ padding: "18px 36px", background: "rgba(34,197,94,0.1)", color: "#22c55e", borderRadius: 16, border: "none", fontWeight: 800, cursor: 'pointer' }}>View Report</button>
                        </div>
                      )}
                      {app.status === 'CANCELLED' && (
                        <span style={{ fontSize: 13, fontWeight: 800, color: "#ef4444", textTransform: 'uppercase', letterSpacing: '0.1em' }}>VOIDED</span>
                      )}
                      {app.status === 'NO_SHOW' && (
                        <span style={{ fontSize: 13, fontWeight: 800, color: "#f59e0b", textTransform: 'uppercase', letterSpacing: '0.1em' }}>NO SHOW (MISSED)</span>
                      )}
                    </div>
                  </div>
                )) : (
                  <div style={{ textAlign: 'center', padding: "100px", background: surface, borderRadius: 48, border: `1px dashed ${border}` }}>
                    <Activity size={80} color={muted} style={{ margin: '0 auto 30px', opacity: 0.3 }} />
                    <h3 style={{ fontSize: 24, fontWeight: 900, marginBottom: 10 }}>No {activeTab} Activity</h3>
                    <p style={{ color: muted, fontSize: 16 }}>Your medical sessions will appear here once scheduled or completed.</p>
                  </div>
                )}
              </div>
            </div>
          </FadeUp>

          <footer style={{ textAlign: "center", opacity: 0.4 }}>
            <p className="text-[13px] font-black tracking-[0.6em] uppercase">HealthCare+ v2.0 · Refined care for everyone</p>
          </footer>
        </div>
      </main>

      {/* Review Dialog Overlay */}
      {reviewDoctorId && (
        <div style={{ position: 'fixed', top: 0, left: 0, width: '100vw', height: '100vh', background: 'rgba(0,0,0,0.5)', backdropFilter: 'blur(10px)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 100 }}>
          <div style={{ background: surface, border: `1px solid ${border}`, borderRadius: 40, padding: '40px', maxWidth: 480, width: '90%', boxShadow: '0 40px 100px rgba(0,0,0,0.2)' }}>
            <h2 style={{ fontSize: 28, fontWeight: 900, marginBottom: 10, letterSpacing: '-0.02em' }}>Write a Review</h2>
            <p style={{ color: muted, fontSize: 14, marginBottom: 30 }}>Share your consulting experience with <span style={{ color: textCol, fontWeight: 800 }}>{reviewDoctorName}</span>.</p>
            
            {reviewSuccess ? (
              <div style={{ textAlign: 'center', padding: '20px 0' }}>
                <div style={{ width: 64, height: 64, background: 'rgba(34,197,94,0.1)', color: '#22c55e', borderRadius: '50%', display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 20px' }}>
                  <CheckCircle2 size={36} />
                </div>
                <p style={{ fontWeight: 800, color: textCol, fontSize: 16 }}>Review Submitted Successfully!</p>
                <button 
                  onClick={() => {
                    setReviewDoctorId(null);
                    setReviewSuccess(false);
                    setReviewText('');
                    setRating(5);
                  }}
                  style={{ marginTop: 24, padding: '12px 24px', background: '#2563eb', color: '#fff', borderRadius: 12, border: 'none', fontWeight: 800, cursor: 'pointer' }}
                >
                  Close Window
                </button>
              </div>
            ) : (
              <>
                {/* Stars Selector */}
                <div style={{ display: 'flex', justifyContent: 'center', gap: 10, marginBottom: 30 }}>
                  {[1, 2, 3, 4, 5].map((star) => (
                    <button 
                      key={star} 
                      onClick={() => setRating(star)} 
                      style={{ background: 'none', border: 'none', cursor: 'pointer', outline: 'none' }}
                    >
                      <Star 
                        size={32} 
                        fill={star <= rating ? '#f59e0b' : 'none'} 
                        color={star <= rating ? '#f59e0b' : muted} 
                      />
                    </button>
                  ))}
                </div>

                <textarea
                  value={reviewText}
                  onChange={(e) => setReviewText(e.target.value)}
                  placeholder="Describe your session, treatment, or doctor guidance..."
                  style={{ width: '100%', height: 120, padding: '16px', background: dark ? '#0a0f1d' : '#f8fafc', border: `1px solid ${border}`, borderRadius: 16, color: textCol, fontSize: 14, resize: 'none', outline: 'none', marginBottom: 30 }}
                />

                {reviewError && (
                  <div style={{ padding: '12px 16px', borderRadius: 12, background: 'rgba(239,68,68,0.1)', color: '#ef4444', fontSize: 13, fontWeight: 700, marginBottom: 20 }}>
                    {reviewError}
                  </div>
                )}

                <div style={{ display: 'flex', gap: 15 }}>
                  <button 
                    onClick={() => {
                      setReviewDoctorId(null);
                      setReviewText('');
                      setReviewError('');
                    }}
                    style={{ flex: 1, padding: '16px', background: 'rgba(239,68,68,0.1)', color: '#ef4444', borderRadius: 12, border: 'none', fontWeight: 800, cursor: 'pointer' }}
                  >
                    Cancel
                  </button>
                  <button 
                    onClick={async () => {
                      if (!patient?.id) {
                        setReviewError('Patient profile not loaded.');
                        return;
                      }
                      setSubmittingReview(true);
                      setReviewError('');
                      try {
                        await addReview(patient.id, reviewDoctorId, rating, reviewText);
                        await invalidate();
                        setReviewSuccess(true);
                      } catch (err) {
                        console.error(err);
                        setReviewError(err.response?.data?.message || 'Failed to submit review. Please try again.');
                      } finally {
                        setSubmittingReview(false);
                      }
                    }}
                    disabled={submittingReview}
                    style={{ flex: 1, padding: '16px', background: '#2563eb', color: '#fff', borderRadius: 12, border: 'none', fontWeight: 800, cursor: 'pointer' }}
                  >
                    {submittingReview ? 'Sending...' : 'Submit'}
                  </button>
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Report Modal */}
      {reportAppt && (
        <div style={{ position: 'fixed', top: 0, left: 0, width: '100vw', height: '100vh', background: 'rgba(0,0,0,0.5)', backdropFilter: 'blur(10px)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 100 }}>
          <div style={{ background: surface, border: `1px solid ${border}`, borderRadius: 32, padding: '40px', maxWidth: 520, width: '90%' }}>
            <h2 style={{ fontSize: 24, fontWeight: 900, marginBottom: 8 }}>Consultation Report</h2>
            <p style={{ color: muted, fontSize: 14, marginBottom: 24 }}>{reportAppt.doctorName} · {reportAppt.date} at {reportAppt.time}</p>
            <div style={{ padding: '18px', borderRadius: 16, background: dark ? '#0a0f1d' : '#f8fafc', border: `1px solid ${border}`, marginBottom: 24 }}>
              <p style={{ fontSize: 11, fontWeight: 900, textTransform: 'uppercase', color: '#10b981', marginBottom: 8 }}>Summary & Prescription</p>
              <p style={{ fontSize: 14, lineHeight: 1.6, margin: 0 }}>{reportAppt.summary || 'No clinical summary logged by the doctor yet.'}</p>
            </div>
            <button onClick={() => setReportAppt(null)} style={{ width: '100%', padding: '14px', background: '#2563eb', color: '#fff', borderRadius: 12, border: 'none', fontWeight: 800, cursor: 'pointer' }}>Close</button>
          </div>
        </div>
      )}

      {/* Reschedule Modal */}
      {rescheduleAppt && (
        <div style={{ position: 'fixed', top: 0, left: 0, width: '100vw', height: '100vh', background: 'rgba(0,0,0,0.5)', backdropFilter: 'blur(10px)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 100 }}>
          <div style={{ background: surface, border: `1px solid ${border}`, borderRadius: 32, padding: '40px', maxWidth: 540, width: '90%' }}>
            <h2 style={{ fontSize: 24, fontWeight: 900, marginBottom: 8 }}>Reschedule Appointment</h2>
            <p style={{ color: muted, fontSize: 14, marginBottom: 20 }}>Select a new open slot with {rescheduleAppt.doctorName}</p>
            {loadingRescheduleSlots ? (
              <p style={{ color: muted, padding: '20px 0' }}>Loading available slots...</p>
            ) : rescheduleSlots.length > 0 ? (
              <div style={{ maxHeight: 280, overflowY: 'auto', display: 'grid', gap: 10, marginBottom: 24 }}>
                {rescheduleSlots.map(s => (
                  <button
                    key={s.slotId}
                    type="button"
                    onClick={() => setSelectedNewSlotId(s.slotId)}
                    style={{
                      padding: '12px 16px',
                      borderRadius: 12,
                      border: `2px solid ${selectedNewSlotId === s.slotId ? '#2563eb' : border}`,
                      background: selectedNewSlotId === s.slotId ? 'rgba(37,99,235,0.08)' : 'transparent',
                      color: textCol,
                      textAlign: 'left',
                      fontWeight: 700,
                      cursor: 'pointer'
                    }}
                  >
                    {s.slotDate} · {s.startTime?.substring(0, 5)} - {s.endTime?.substring(0, 5)}
                  </button>
                ))}
              </div>
            ) : (
              <p style={{ color: muted, padding: '20px 0' }}>No other open slots available for this doctor.</p>
            )}
            <div style={{ display: 'flex', gap: 12 }}>
              <button onClick={() => setRescheduleAppt(null)} style={{ flex: 1, padding: '14px', background: 'rgba(239,68,68,0.1)', color: '#ef4444', borderRadius: 12, border: 'none', fontWeight: 800, cursor: 'pointer' }}>Cancel</button>
              <button onClick={handleConfirmReschedule} disabled={!selectedNewSlotId || rescheduling} style={{ flex: 1, padding: '14px', background: selectedNewSlotId ? '#2563eb' : muted, color: '#fff', borderRadius: 12, border: 'none', fontWeight: 800, cursor: selectedNewSlotId ? 'pointer' : 'not-allowed' }}>
                {rescheduling ? 'Rescheduling...' : 'Confirm New Slot'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default MyAppointments;
