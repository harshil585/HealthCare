import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  getLocalDateString,
  filterFutureSlots,
  isCancelLocked,
  getRoleDashboardPath,
} from '../src/utils/appointmentUtils.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const srcDir = path.resolve(__dirname, '../src');

test('getLocalDateString formats YYYY-MM-DD in local time', () => {
  const d = new Date(2026, 11, 5, 1, 30, 0); // Dec 5, 2026 01:30 local
  assert.equal(getLocalDateString(d), '2026-12-05');
});

test('filterFutureSlots excludes past dates and past times today', () => {
  const now = new Date(2026, 11, 10, 14, 0, 0); // Dec 10, 2026 14:00
  const slots = [
    { slotId: 1, slotDate: '2026-12-09', startTime: '16:00:00' }, // past day
    { slotId: 2, slotDate: '2026-12-10', startTime: '10:00:00' }, // past time today
    { slotId: 3, slotDate: '2026-12-10', startTime: '15:00:00' }, // future today
    { slotId: 4, slotDate: '2026-12-11', startTime: '09:00:00' }, // tomorrow
  ];

  const allFuture = filterFutureSlots(slots, '', now);
  assert.deepEqual(allFuture.map((s) => s.slotId), [3, 4]);

  const filteredTomorrow = filterFutureSlots(slots, '2026-12-11', now);
  assert.deepEqual(filteredTomorrow.map((s) => s.slotId), [4]);
});

test('isCancelLocked locks cancellation within 2 hours of start time', () => {
  const now = new Date(2026, 11, 10, 14, 30, 0);
  assert.equal(isCancelLocked('2026-12-10', '16:00:00', now), true); // 1.5h away
  assert.equal(isCancelLocked('2026-12-10', '18:00:00', now), false); // 3.5h away
});

test('getRoleDashboardPath maps roles correctly', () => {
  assert.equal(getRoleDashboardPath('ADMIN'), '/admin/dashboard');
  assert.equal(getRoleDashboardPath('DOCTOR'), '/doctor/dashboard');
  assert.equal(getRoleDashboardPath('PATIENT'), '/patient/dashboard');
});

test('Active frontend pages contain no silent mock fallbacks or hardcoded developer paths', () => {
  const checkedFiles = [
    'pages/Login.jsx',
    'pages/Register.jsx',
    'context/DataContext.jsx',
    'pages/patient/BookAppointment.jsx',
    'pages/patient/MyAppointments.jsx',
    'pages/patient/Notifications.jsx',
    'pages/doctor/DoctorDashboard.jsx',
    'pages/doctor/Notifications.jsx',
    'services/api.js',
  ];

  for (const rel of checkedFiles) {
    const content = fs.readFileSync(path.join(srcDir, rel), 'utf8');
    assert.equal(content.includes('mock-jwt-token'), false, `${rel} must not contain mock-jwt-token`);
    assert.equal(content.includes("'mock-token'"), false, `${rel} must not contain mock-token`);
    assert.equal(content.includes('id: 999'), false, `${rel} must not fabricate patient id 999`);
    assert.equal(content.includes('id: 888'), false, `${rel} must not fabricate doctor id 888`);
    assert.equal(content.includes('Harshil\\Documents'), false, `${rel} must not contain hardcoded local Windows path`);
  }
});
