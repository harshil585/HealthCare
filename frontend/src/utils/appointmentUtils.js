export const getLocalDateString = (date = new Date()) => {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
};

export const filterFutureSlots = (slots = [], filterDate = '', now = new Date()) => {
  const todayStr = getLocalDateString(now);
  return (slots || [])
    .filter((s) => {
      if (!s || !s.slotDate) return false;
      if (s.slotDate < todayStr) return false;
      if (s.slotDate === todayStr && s.startTime) {
        const [h, m] = s.startTime.split(':').map(Number);
        const slotTime = new Date(now);
        slotTime.setHours(h, m, 0, 0);
        if (slotTime <= now) return false;
      }
      return true;
    })
    .filter((s) => !filterDate || s.slotDate === filterDate);
};

export const isCancelLocked = (dateStr, startTimeStr, now = new Date()) => {
  if (!dateStr || !startTimeStr) return false;
  const [year, month, day] = dateStr.split('-').map(Number);
  const [hours, minutes] = startTimeStr.split(':').map(Number);
  const meetingStartTime = new Date(year, month - 1, day, hours, minutes, 0);
  const lockThreshold = new Date(meetingStartTime.getTime() - 2 * 60 * 60 * 1000);
  return now > lockThreshold;
};

export const getRoleDashboardPath = (role) => {
  if (role === 'ADMIN') return '/admin/dashboard';
  if (role === 'DOCTOR') return '/doctor/dashboard';
  return '/patient/dashboard';
};
