package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.entity.Doctor;
import com.healthcare.healthcare_system.entity.DoctorAvailability;
import com.healthcare.healthcare_system.entity.DoctorBlockedDate;
import com.healthcare.healthcare_system.entity.Slot;
import com.healthcare.healthcare_system.exception.ResourceNotFoundException;
import com.healthcare.healthcare_system.repository.DoctorAvailabilityRepository;
import com.healthcare.healthcare_system.repository.DoctorBlockedDateRepository;
import com.healthcare.healthcare_system.repository.DoctorRepository;
import com.healthcare.healthcare_system.repository.SlotRepository;
import com.healthcare.healthcare_system.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class SlotService {

    @Autowired
    private SlotRepository slotRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private DoctorAvailabilityRepository availabilityRepository;

    @Autowired(required = false)
    private DoctorBlockedDateRepository blockedDateRepository;

    private void validateDoctorApproved(Doctor doctor) {
        if (doctor.getStatus() != Doctor.Status.APPROVED || Boolean.FALSE.equals(doctor.getIsActive())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Doctor is not approved or is currently inactive");
        }
    }

    private void validateDoctorOwnership(Doctor doctor) {
        String ownerEmail = doctor.getUser() != null ? doctor.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You can only manage your own schedule and slots.");
    }

    private void validateSlotFutureAndRange(LocalDate date, LocalTime startTime, LocalTime endTime) {
        if (date == null || startTime == null || endTime == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Slot date, start time, and end time are required");
        }
        if (!startTime.isBefore(endTime)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Slot start time must be before end time");
        }
        if (LocalDateTime.of(date, startTime).isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot create or book slots in the past");
        }
    }

    private boolean isSlotAvailableNow(Slot slot, LocalDateTime now) {
        if (Boolean.TRUE.equals(slot.getIsBooked())) {
            return false;
        }
        if (slot.getReservedUntil() != null && !slot.getReservedUntil().isBefore(now)) {
            return false;
        }
        if (slot.getSlotDate() != null && slot.getStartTime() != null) {
            return LocalDateTime.of(slot.getSlotDate(), slot.getStartTime()).isAfter(now);
        }
        return true;
    }

    // CREATE SLOT
    public Slot createSlot(Long doctorId, Slot slot) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        validateDoctorOwnership(doctor);
        validateDoctorApproved(doctor);
        validateSlotFutureAndRange(slot.getSlotDate(), slot.getStartTime(), slot.getEndTime());

        List<Slot> existingOnDate = slotRepository.findByDoctor_DoctorIdAndSlotDate(doctorId, slot.getSlotDate());
        boolean overlaps = existingOnDate.stream().anyMatch(s ->
                slot.getStartTime().isBefore(s.getEndTime()) && slot.getEndTime().isAfter(s.getStartTime()));
        if (overlaps) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot overlaps with an existing slot on this date");
        }

        slot.setDoctor(doctor);
        slot.setIsBooked(false);
        return slotRepository.save(slot);
    }

    // GET ALL SLOTS
    public List<Slot> getSlotsByDoctor(Long doctorId) {
        return slotRepository.findByDoctor_DoctorId(doctorId);
    }

    // GET AVAILABLE SLOTS
    public List<Slot> getAvailableSlots(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        if (doctor.getStatus() != Doctor.Status.APPROVED || Boolean.FALSE.equals(doctor.getIsActive())) {
            return List.of();
        }
        Set<LocalDate> blockedDates = getBlockedDateSet(doctorId);
        List<Slot> slots = slotRepository.findByDoctor_DoctorIdAndIsBookedFalse(doctorId);
        LocalDateTime now = LocalDateTime.now();
        return slots.stream()
                .filter(slot -> slot.getSlotDate() == null || !blockedDates.contains(slot.getSlotDate()))
                .filter(slot -> isSlotAvailableNow(slot, now))
                .toList();
    }

    public List<Slot> getAvailableSlotsByDate(Long doctorId, LocalDate date) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        if (doctor.getStatus() != Doctor.Status.APPROVED || Boolean.FALSE.equals(doctor.getIsActive())) {
            return List.of();
        }
        if (date != null && isDateBlocked(doctorId, date)) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now();
        return slotRepository.findByDoctor_DoctorIdAndSlotDate(doctorId, date).stream()
                .filter(slot -> isSlotAvailableNow(slot, now))
                .toList();
    }

    private Set<LocalDate> getBlockedDateSet(Long doctorId) {
        if (blockedDateRepository == null) {
            return Set.of();
        }
        return blockedDateRepository.findByDoctor_DoctorIdOrderByBlockedDateAsc(doctorId).stream()
                .map(DoctorBlockedDate::getBlockedDate)
                .collect(Collectors.toSet());
    }

    private boolean isDateBlocked(Long doctorId, LocalDate date) {
        return blockedDateRepository != null && date != null
                && blockedDateRepository.existsByDoctor_DoctorIdAndBlockedDate(doctorId, date);
    }

    @Transactional
    public Slot reserveSlot(Long slotId) {
        Slot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        if (Boolean.TRUE.equals(slot.getIsBooked())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot is already booked");
        }

        if (slot.getDoctor() != null) {
            validateDoctorApproved(slot.getDoctor());
        }

        LocalDateTime now = LocalDateTime.now();
        if (slot.getSlotDate() != null && slot.getStartTime() != null
                && !LocalDateTime.of(slot.getSlotDate(), slot.getStartTime()).isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot reserve a past slot");
        }

        LocalDateTime reservedUntil = now.plusMinutes(3);
        String callerEmail = SecurityUtils.getCurrentEmail();

        int updatedRows = (callerEmail != null)
                ? slotRepository.reserveSlotAtomicallyForUser(slotId, reservedUntil, now, callerEmail)
                : slotRepository.reserveSlotAtomically(slotId, reservedUntil, now);

        if (updatedRows == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot is currently reserved by another patient or already booked");
        }

        slot.setReservedUntil(reservedUntil);
        slot.setReservedByEmail(callerEmail);
        return slot;
    }

    @Transactional
    public Slot releaseSlot(Long slotId) {
        Slot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        String callerEmail = SecurityUtils.getCurrentEmail();
        if (callerEmail != null && !SecurityUtils.isAdmin()
                && slot.getReservedByEmail() != null
                && !slot.getReservedByEmail().equalsIgnoreCase(callerEmail)
                && slot.getReservedUntil() != null
                && slot.getReservedUntil().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot release another patient's active slot reservation");
        }

        slotRepository.releaseSlotAtomically(slotId);
        slot.setReservedUntil(null);
        slot.setReservedByEmail(null);
        return slot;
    }

    public void deleteSlot(Long slotId) {
        Slot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));
        if (slot.getDoctor() != null) {
            validateDoctorOwnership(slot.getDoctor());
        }
        if (Boolean.TRUE.equals(slot.getIsBooked())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete a booked slot. Cancel the appointment first.");
        }
        slotRepository.deleteById(slotId);
    }

    @Transactional
    public List<Slot> createBulkSlots(Long doctorId, LocalDate date, LocalTime shiftStart) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        validateDoctorOwnership(doctor);
        validateDoctorApproved(doctor);

        if (date == null || shiftStart == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date and shift start time are required");
        }
        if (date.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot create bulk slots in the past");
        }

        Set<LocalTime> existingStartTimes = slotRepository.findByDoctor_DoctorIdAndSlotDate(doctorId, date).stream()
                .map(Slot::getStartTime)
                .collect(Collectors.toSet());

        List<Slot> createdSlots = new ArrayList<>();
        LocalTime currentStart = shiftStart;

        for (int i = 0; i < 16; i++) {
            if (!existingStartTimes.contains(currentStart)) {
                Slot slot = new Slot();
                slot.setDoctor(doctor);
                slot.setSlotDate(date);
                slot.setStartTime(currentStart);
                slot.setEndTime(currentStart.plusMinutes(30));
                slot.setIsBooked(false);
                createdSlots.add(slotRepository.save(slot));
            }
            currentStart = currentStart.plusMinutes(30);
        }

        return createdSlots;
    }

    public Slot updateSlot(Long slotId, Slot slotDetails) {
        Slot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        if (slot.getDoctor() != null) {
            validateDoctorOwnership(slot.getDoctor());
        }
        if (Boolean.TRUE.equals(slot.getIsBooked())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot modify a booked slot");
        }

        validateSlotFutureAndRange(slotDetails.getSlotDate(), slotDetails.getStartTime(), slotDetails.getEndTime());

        slot.setSlotDate(slotDetails.getSlotDate());
        slot.setStartTime(slotDetails.getStartTime());
        slot.setEndTime(slotDetails.getEndTime());
        if (slotDetails.getIsBooked() != null) {
            slot.setIsBooked(slotDetails.getIsBooked());
        }

        return slotRepository.save(slot);
    }

    public List<DoctorAvailability> getAvailabilities(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        validateDoctorOwnership(doctor);
        return availabilityRepository.findByDoctor_DoctorId(doctorId);
    }

    @Transactional
    public DoctorAvailability saveAvailability(Long doctorId, DoctorAvailability availability) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        validateDoctorOwnership(doctor);

        if (availability.getDayOfWeek() == null || availability.getDayOfWeek().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Day of week is required");
        }
        String normalizedDay;
        try {
            normalizedDay = DayOfWeek.valueOf(availability.getDayOfWeek().trim().toUpperCase()).name();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid dayOfWeek: " + availability.getDayOfWeek());
        }

        if (availability.getStartTime() == null || availability.getEndTime() == null
                || !availability.getStartTime().isBefore(availability.getEndTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start time must be before end time");
        }

        int duration = availability.getSlotDurationMinutes() != null ? availability.getSlotDurationMinutes() : 30;
        if (duration < 5 || duration > 240) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Slot duration must be between 5 and 240 minutes");
        }

        LocalTime breakStart = availability.getBreakStartTime();
        LocalTime breakEnd = availability.getBreakEndTime();
        if ((breakStart != null && breakEnd == null) || (breakStart == null && breakEnd != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both break start and break end times are required when setting a break");
        }
        if (breakStart != null && breakEnd != null) {
            if (!breakStart.isBefore(breakEnd)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Break start time must be before break end time");
            }
            if (breakStart.isBefore(availability.getStartTime()) || breakEnd.isAfter(availability.getEndTime())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Break window must lie within shift start and end times");
            }
        }

        availability.setDoctor(doctor);
        availability.setDayOfWeek(normalizedDay);
        availability.setSlotDurationMinutes(duration);
        availability.setBreakStartTime(breakStart);
        availability.setBreakEndTime(breakEnd);
        if (availability.getIsActive() == null) {
            availability.setIsActive(true);
        }

        List<DoctorAvailability> existingForDay =
                availabilityRepository.findByDoctor_DoctorIdAndDayOfWeek(doctorId, normalizedDay);

        DoctorAvailability saved;
        if (availability.getId() != null) {
            DoctorAvailability current = availabilityRepository.findById(availability.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Availability template not found"));
            if (!doctorId.equals(current.getDoctor().getDoctorId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Template does not belong to this doctor");
            }
            current.setDayOfWeek(normalizedDay);
            current.setStartTime(availability.getStartTime());
            current.setEndTime(availability.getEndTime());
            current.setSlotDurationMinutes(duration);
            current.setBreakStartTime(breakStart);
            current.setBreakEndTime(breakEnd);
            current.setIsActive(availability.getIsActive());
            saved = availabilityRepository.save(current);
        } else if (!existingForDay.isEmpty()) {
            DoctorAvailability overlapping = existingForDay.stream()
                    .filter(e -> availability.getStartTime().isBefore(e.getEndTime())
                            && availability.getEndTime().isAfter(e.getStartTime()))
                    .findFirst()
                    .orElse(null);
            if (overlapping != null) {
                overlapping.setStartTime(availability.getStartTime());
                overlapping.setEndTime(availability.getEndTime());
                overlapping.setSlotDurationMinutes(duration);
                overlapping.setBreakStartTime(breakStart);
                overlapping.setBreakEndTime(breakEnd);
                overlapping.setIsActive(availability.getIsActive());
                saved = availabilityRepository.save(overlapping);
            } else {
                saved = availabilityRepository.save(availability);
            }
        } else {
            saved = availabilityRepository.save(availability);
        }

        return saved;
    }

    public List<DoctorBlockedDate> getBlockedDates(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        validateDoctorOwnership(doctor);
        return blockedDateRepository != null
                ? blockedDateRepository.findByDoctor_DoctorIdOrderByBlockedDateAsc(doctorId)
                : List.of();
    }

    @Transactional
    public DoctorBlockedDate addBlockedDate(Long doctorId, LocalDate blockedDate, String reason) {
        if (blockedDateRepository == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Blocked dates repository unavailable");
        }
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        validateDoctorOwnership(doctor);

        if (blockedDate == null || blockedDate.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Blocked date must be today or in the future");
        }

        DoctorBlockedDate entity = blockedDateRepository.findByDoctor_DoctorIdAndBlockedDate(doctorId, blockedDate)
                .orElseGet(DoctorBlockedDate::new);
        entity.setDoctor(doctor);
        entity.setBlockedDate(blockedDate);
        entity.setReason(reason != null ? reason.trim() : null);
        DoctorBlockedDate saved = blockedDateRepository.save(entity);

        // Remove only open, non-actively-reserved slots on that date while preserving booked appointments
        LocalDateTime now = LocalDateTime.now();
        List<Slot> slotsOnDate = slotRepository.findByDoctor_DoctorIdAndSlotDate(doctorId, blockedDate);
        List<Slot> deletable = slotsOnDate.stream()
                .filter(s -> !Boolean.TRUE.equals(s.getIsBooked()))
                .filter(s -> s.getReservedUntil() == null || s.getReservedUntil().isBefore(now))
                .toList();
        if (!deletable.isEmpty()) {
            slotRepository.deleteAll(deletable);
        }

        return saved;
    }

    @Transactional
    public void deleteBlockedDate(Long blockedDateId) {
        if (blockedDateRepository == null) return;
        DoctorBlockedDate blocked = blockedDateRepository.findById(blockedDateId)
                .orElseThrow(() -> new ResourceNotFoundException("Blocked date entry not found"));
        Doctor doctor = blocked.getDoctor();
        if (doctor != null) {
            validateDoctorOwnership(doctor);
        }
        LocalDate date = blocked.getBlockedDate();
        blockedDateRepository.delete(blocked);

        if (doctor != null && date != null && !date.isBefore(LocalDate.now())
                && doctor.getStatus() == Doctor.Status.APPROVED && !Boolean.FALSE.equals(doctor.getIsActive())) {
            List<DoctorAvailability> templates = availabilityRepository.findByDoctor_DoctorIdAndIsActiveTrue(doctor.getDoctorId());
            String dayStr = date.getDayOfWeek().name();
            for (DoctorAvailability temp : templates) {
                if (temp.getDayOfWeek().equalsIgnoreCase(dayStr)) {
                    generateSlotsForDate(doctor, date, temp);
                }
            }
        }
    }

    @Transactional
    public void deleteAvailability(Long availabilityId) {
        DoctorAvailability avail = availabilityRepository.findById(availabilityId)
                .orElseThrow(() -> new ResourceNotFoundException("Availability template not found"));
        if (avail.getDoctor() != null) {
            validateDoctorOwnership(avail.getDoctor());
        }
        availabilityRepository.delete(avail);
    }

    // GENERATE SLOTS FOR DATE RANGE ON-DEMAND
    public void generateSlotsForDateRange(Long doctorId, LocalDate startDate, LocalDate endDate) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        validateDoctorOwnership(doctor);
        validateDoctorApproved(doctor);

        List<DoctorAvailability> templates = availabilityRepository.findByDoctor_DoctorIdAndIsActiveTrue(doctorId);
        if (templates.isEmpty()) return;

        LocalDate currentDate = startDate.isBefore(LocalDate.now()) ? LocalDate.now() : startDate;
        while (!currentDate.isAfter(endDate)) {
            String dayOfWeekStr = currentDate.getDayOfWeek().toString();
            for (DoctorAvailability temp : templates) {
                if (temp.getDayOfWeek().equalsIgnoreCase(dayOfWeekStr)) {
                    generateSlotsForDate(doctor, currentDate, temp);
                }
            }
            currentDate = currentDate.plusDays(1);
        }
    }

    // HELPER: GENERATE SLOTS FOR A SPECIFIC DATE (Supports multiple shifts, break windows, blocked dates, and duplicate avoidance)
    public void generateSlotsForDate(Doctor doctor, LocalDate date, DoctorAvailability template) {
        if (doctor == null || date == null || template == null) return;
        if (date.isBefore(LocalDate.now())) return;
        if (doctor.getStatus() != Doctor.Status.APPROVED || Boolean.FALSE.equals(doctor.getIsActive())) return;
        if (isDateBlocked(doctor.getDoctorId(), date)) return;

        List<Slot> existingSlots = slotRepository.findByDoctor_DoctorIdAndSlotDate(doctor.getDoctorId(), date);
        Set<LocalTime> existingStartTimes = existingSlots.stream()
                .map(Slot::getStartTime)
                .collect(Collectors.toSet());

        LocalTime currentStart = template.getStartTime();
        LocalTime endLimit = template.getEndTime();
        int step = template.getSlotDurationMinutes() != null && template.getSlotDurationMinutes() > 0
                ? template.getSlotDurationMinutes() : 30;
        LocalTime breakStart = template.getBreakStartTime();
        LocalTime breakEnd = template.getBreakEndTime();

        LocalDateTime now = LocalDateTime.now();

        while (currentStart.plusMinutes(step).isBefore(endLimit) || currentStart.plusMinutes(step).equals(endLimit)) {
            LocalTime candidateEnd = currentStart.plusMinutes(step);
            if (breakStart != null && breakEnd != null
                    && currentStart.isBefore(breakEnd) && candidateEnd.isAfter(breakStart)) {
                currentStart = currentStart.isBefore(breakEnd) ? breakEnd : currentStart.plusMinutes(step);
                continue;
            }
            if (!existingStartTimes.contains(currentStart)
                    && LocalDateTime.of(date, currentStart).isAfter(now)) {
                Slot slot = new Slot();
                slot.setDoctor(doctor);
                slot.setSlotDate(date);
                slot.setStartTime(currentStart);
                slot.setEndTime(candidateEnd);
                slot.setIsBooked(false);
                try {
                    slotRepository.save(slot);
                } catch (DataIntegrityViolationException ignored) {
                    // Concurrent generation attempted same (doctor, date, startTime)
                }
                existingStartTimes.add(currentStart);
            }
            currentStart = candidateEnd;
        }
    }

    // SEED SLOTS FOR THE NEXT N DAYS IMMEDIATELY
    public void seedSlotsForNextDays(Long doctorId, int daysLimit) {
        int safeDays = Math.max(1, Math.min(daysLimit, 90));
        LocalDate start = LocalDate.now();
        LocalDate end = LocalDate.now().plusDays(safeDays);
        generateSlotsForDateRange(doctorId, start, end);
    }

    // BATCH ROLLING SLOT POPULATOR (Used at startup and daily midnight cron across all active approved doctors)
    @Transactional
    public int ensureRollingWindowSlotsForAllActiveDoctors(int daysWindow) {
        int safeDays = Math.max(1, Math.min(daysWindow, 90));
        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusDays(safeDays);
        LocalDateTime now = LocalDateTime.now();

        List<DoctorAvailability> activeTemplates = availabilityRepository.findByIsActiveTrue();
        if (activeTemplates.isEmpty()) {
            return 0;
        }

        Map<Long, List<DoctorAvailability>> byDoctor = activeTemplates.stream()
                .filter(t -> t.getDoctor() != null
                        && t.getDoctor().getStatus() == Doctor.Status.APPROVED
                        && !Boolean.FALSE.equals(t.getDoctor().getIsActive()))
                .collect(Collectors.groupingBy(t -> t.getDoctor().getDoctorId()));

        int totalCreated = 0;
        for (Map.Entry<Long, List<DoctorAvailability>> entry : byDoctor.entrySet()) {
            Long doctorId = entry.getKey();
            List<DoctorAvailability> templates = entry.getValue();
            Doctor doctor = templates.get(0).getDoctor();

            Set<LocalDate> blockedDates = getBlockedDateSet(doctorId);
            Map<LocalDate, Set<LocalTime>> existingMap = new HashMap<>();
            for (Slot s : slotRepository.findByDoctor_DoctorIdAndSlotDateBetween(doctorId, today, endDate)) {
                existingMap.computeIfAbsent(s.getSlotDate(), k -> new HashSet<>()).add(s.getStartTime());
            }

            List<Slot> toInsert = new ArrayList<>();
            LocalDate d = today;
            while (!d.isAfter(endDate)) {
                if (!blockedDates.contains(d)) {
                    String dayName = d.getDayOfWeek().name();
                    Set<LocalTime> dayExisting = existingMap.computeIfAbsent(d, k -> new HashSet<>());
                    for (DoctorAvailability temp : templates) {
                        if (!temp.getDayOfWeek().equalsIgnoreCase(dayName)) continue;
                        LocalTime currentStart = temp.getStartTime();
                        LocalTime endLimit = temp.getEndTime();
                        int step = temp.getSlotDurationMinutes() != null && temp.getSlotDurationMinutes() > 0
                                ? temp.getSlotDurationMinutes() : 30;
                        LocalTime breakStart = temp.getBreakStartTime();
                        LocalTime breakEnd = temp.getBreakEndTime();

                        while (currentStart.plusMinutes(step).isBefore(endLimit) || currentStart.plusMinutes(step).equals(endLimit)) {
                            LocalTime candidateEnd = currentStart.plusMinutes(step);
                            if (breakStart != null && breakEnd != null
                                    && currentStart.isBefore(breakEnd) && candidateEnd.isAfter(breakStart)) {
                                currentStart = currentStart.isBefore(breakEnd) ? breakEnd : currentStart.plusMinutes(step);
                                continue;
                            }
                            if (!dayExisting.contains(currentStart) && LocalDateTime.of(d, currentStart).isAfter(now)) {
                                Slot slot = new Slot();
                                slot.setDoctor(doctor);
                                slot.setSlotDate(d);
                                slot.setStartTime(currentStart);
                                slot.setEndTime(candidateEnd);
                                slot.setIsBooked(false);
                                toInsert.add(slot);
                                dayExisting.add(currentStart);
                            }
                            currentStart = candidateEnd;
                        }
                    }
                }
                d = d.plusDays(1);
            }
            if (!toInsert.isEmpty()) {
                slotRepository.saveAll(toInsert);
                totalCreated += toInsert.size();
            }
        }
        return totalCreated;
    }
}
