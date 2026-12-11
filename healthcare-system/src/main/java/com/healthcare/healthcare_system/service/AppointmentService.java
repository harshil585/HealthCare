package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.entity.*;
import com.healthcare.healthcare_system.exception.ResourceNotFoundException;
import com.healthcare.healthcare_system.repository.*;
import com.healthcare.healthcare_system.util.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AppointmentService {

    private static final Logger logger = LoggerFactory.getLogger(AppointmentService.class);

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private SlotRepository slotRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private InAppNotificationService inAppNotificationService;

    private void validatePatientOwnership(Patient patient) {
        String ownerEmail = patient.getUser() != null ? patient.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You cannot view or book for another patient.");
    }

    private void validateAppointmentAccess(Appointment appointment, String action) {
        if (SecurityUtils.getAuth() == null || SecurityUtils.isAdmin()) {
            return;
        }
        String currentEmail = SecurityUtils.getCurrentEmail();
        boolean isPatientOwner = appointment.getPatient() != null &&
                appointment.getPatient().getUser() != null &&
                currentEmail != null &&
                currentEmail.equalsIgnoreCase(appointment.getPatient().getUser().getEmail());

        boolean isDoctorOwner = appointment.getDoctor() != null &&
                appointment.getDoctor().getUser() != null &&
                currentEmail != null &&
                currentEmail.equalsIgnoreCase(appointment.getDoctor().getUser().getEmail());

        if (!isPatientOwner && !isDoctorOwner) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: You do not have permission to " + action + " this appointment.");
        }
    }

    private void validateDoctorOrAdminAccess(Appointment appointment, String action) {
        if (SecurityUtils.getAuth() == null || SecurityUtils.isAdmin()) {
            return;
        }
        String doctorEmail = appointment.getDoctor() != null && appointment.getDoctor().getUser() != null
                ? appointment.getDoctor().getUser().getEmail()
                : null;
        SecurityUtils.requireOwnerOrAdmin(doctorEmail, "Access denied: Only the assigned doctor or admin can " + action + " this appointment.");
    }

    // BOOK APPOINTMENT
    @Transactional
    public Appointment bookAppointment(Long patientId, Long doctorId, Long slotId, String symptoms, String medicalHistoryPdf) {

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found"));

        validatePatientOwnership(patient);

        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found"));

        if (doctor.getStatus() != Doctor.Status.APPROVED || Boolean.FALSE.equals(doctor.getIsActive())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Doctor is not approved or is currently inactive");
        }

        Slot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Slot not found"));

        if (slot.getDoctor() != null && !doctorId.equals(slot.getDoctor().getDoctorId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected slot does not belong to the selected doctor");
        }

        LocalDateTime now = LocalDateTime.now();
        if (slot.getSlotDate() != null && slot.getStartTime() != null
                && LocalDateTime.of(slot.getSlotDate(), slot.getStartTime()).isBefore(now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot book an appointment in the past");
        }

        if (Boolean.TRUE.equals(slot.getIsBooked())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot already booked");
        }

        String callerEmail = SecurityUtils.getCurrentEmail();
        int claimed = slotRepository.claimSlotForBooking(slotId, now, callerEmail);
        if (claimed == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot is already booked or currently reserved by another patient");
        }

        slot.setIsBooked(true);
        slot.setReservedUntil(null);
        slot.setReservedByEmail(null);

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setSlot(slot);
        appointment.setStatus(Appointment.Status.BOOKED);
        appointment.setSymptoms(symptoms);
        appointment.setMedicalHistoryPdf(medicalHistoryPdf);

        String doctorCleanName = doctor.getUser() != null && doctor.getUser().getName() != null
                ? doctor.getUser().getName().replaceAll("[^a-zA-Z0-9]", "-").toLowerCase()
                : "dr";
        String meetingUrl = "https://meet.jit.si/healthcareplus-" + doctorCleanName + "-" + slotId;
        appointment.setMeetingUrl(meetingUrl);

        Appointment savedAppointment;
        try {
            savedAppointment = appointmentRepository.save(appointment);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            logger.warn("Data integrity violation while booking slot {}: {}", slotId, ex.getMessage());
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot already booked or conflicting appointment", ex);
        }

        // Dispatch notifications
        try {
            String patientMsg = "Dear " + patient.getName() + ",\n\n" +
                    "Your appointment with Dr. " + (doctor.getUser() != null ? doctor.getUser().getName() : "") + " has been booked successfully!\n\n" +
                    "📅 Date: " + slot.getSlotDate() + "\n" +
                    "⏰ Time: " + slot.getStartTime() + " - " + slot.getEndTime() + "\n" +
                    "💻 Jitsi Video Meeting Link: " + meetingUrl + "\n\n" +
                    "Thank you for choosing HealthCare+.";
            if (patient.getUser() != null) {
                notificationService.dispatchNotifications(patient.getPhone(), patient.getUser().getEmail(), patientMsg);
                inAppNotificationService.createNotification(patient.getUser().getUserId(), "Your appointment with Dr. " + (doctor.getUser() != null ? doctor.getUser().getName() : "") + " has been booked successfully!");
            }

            if (doctor.getUser() != null) {
                String doctorMsg = "Dr. " + doctor.getUser().getName() + ",\n\n" +
                        "A new appointment has been scheduled by " + patient.getName() + ".\n\n" +
                        "📅 Date: " + slot.getSlotDate() + "\n" +
                        "⏰ Time: " + slot.getStartTime() + " - " + slot.getEndTime() + "\n" +
                        "💻 Jitsi Video Meeting Link: " + meetingUrl;
                notificationService.dispatchNotifications(doctor.getUser().getPhone(), doctor.getUser().getEmail(), doctorMsg);
                inAppNotificationService.createNotification(doctor.getUser().getUserId(), "A new appointment has been scheduled by " + patient.getName() + " for " + slot.getSlotDate() + ".");
            }
        } catch (Exception e) {
            logger.error("Could not dispatch booking notifications: {}", e.getMessage(), e);
        }

        return savedAppointment;
    }

    // CANCEL APPOINTMENT
    @Transactional
    public Appointment cancelAppointment(Long appointmentId) {

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));

        validateAppointmentAccess(appointment, "cancel");

        if (appointment.getStatus() == Appointment.Status.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Appointment is already cancelled");
        }
        if (appointment.getStatus() == Appointment.Status.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot cancel a completed appointment");
        }
        if (appointment.getStatus() == Appointment.Status.NO_SHOW) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot cancel a missed (NO_SHOW) appointment");
        }

        Slot slot = appointment.getSlot();
        if (slot != null && !SecurityUtils.isAdmin() && SecurityUtils.getAuth() != null
                && slot.getSlotDate() != null && slot.getStartTime() != null) {
            LocalDateTime slotStart = LocalDateTime.of(slot.getSlotDate(), slot.getStartTime());
            if (LocalDateTime.now().isAfter(slotStart.minusHours(2))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Appointments cannot be cancelled within 2 hours of the scheduled start time");
            }
        }

        appointment.setStatus(Appointment.Status.CANCELLED);

        if (slot != null) {
            slot.setIsBooked(false);
            slot.setReservedUntil(null);
            slot.setReservedByEmail(null);
            slotRepository.save(slot);
        }

        Appointment savedAppointment = appointmentRepository.save(appointment);

        try {
            String dateStr = slot != null ? String.valueOf(slot.getSlotDate()) : "scheduled date";
            String timeStr = slot != null ? String.valueOf(slot.getStartTime()) : "";
            String msg = "Appointment Cancellation Alert:\n\n" +
                    "The appointment scheduled for " + dateStr + " at " + timeStr + " has been cancelled.";
            if (appointment.getPatient() != null && appointment.getPatient().getUser() != null) {
                notificationService.dispatchNotifications(appointment.getPatient().getPhone(), appointment.getPatient().getUser().getEmail(), msg);
                inAppNotificationService.createNotification(appointment.getPatient().getUser().getUserId(),
                    "Your appointment on " + dateStr + " has been cancelled.");
            }
            if (appointment.getDoctor() != null && appointment.getDoctor().getUser() != null) {
                notificationService.dispatchNotifications(appointment.getDoctor().getUser().getPhone(), appointment.getDoctor().getUser().getEmail(), msg);
                inAppNotificationService.createNotification(appointment.getDoctor().getUser().getUserId(),
                    "The appointment scheduled by " + (appointment.getPatient() != null ? appointment.getPatient().getName() : "patient") + " for " + dateStr + " has been cancelled.");
            }
        } catch (Exception e) {
            logger.error("Could not dispatch cancellation notifications: {}", e.getMessage(), e);
        }

        return savedAppointment;
    }

    // VIEW PATIENT APPOINTMENTS
    public List<Appointment> getPatientAppointments(Long patientId) {
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found"));

        validatePatientOwnership(patient);

        return appointmentRepository.findByPatient_Id(patientId);
    }

    // VIEW DOCTOR APPOINTMENTS
    public List<Appointment> getDoctorAppointments(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        String ownerEmail = doctor.getUser() != null ? doctor.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You can only view your own appointments.");
        return appointmentRepository.findByDoctor_DoctorId(doctorId);
    }

    // COMPLETE APPOINTMENT
    @Transactional
    public Appointment completeAppointment(Long appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));

        validateDoctorOrAdminAccess(appointment, "complete");

        if (appointment.getStatus() == Appointment.Status.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot complete a cancelled appointment");
        }

        appointment.setStatus(Appointment.Status.COMPLETED);

        Appointment savedAppointment = appointmentRepository.save(appointment);
        try {
            String dateStr = appointment.getSlot() != null ? String.valueOf(appointment.getSlot().getSlotDate()) : "date";
            String docName = appointment.getDoctor() != null && appointment.getDoctor().getUser() != null ? appointment.getDoctor().getUser().getName() : "Doctor";
            String patName = appointment.getPatient() != null ? appointment.getPatient().getName() : "Patient";

            if (appointment.getPatient() != null && appointment.getPatient().getUser() != null) {
                inAppNotificationService.createNotification(appointment.getPatient().getUser().getUserId(),
                    "Your appointment with Dr. " + docName + " on " + dateStr + " is complete. Please submit a review!");

                String patientMsg = "Dear " + patName + ",\n\n" +
                        "Your appointment with Dr. " + docName +
                        " on " + dateStr + " has been completed.\n\n" +
                        "We hope your consultation was helpful! Please take a moment to leave a review.\n\n" +
                        "Thank you for choosing HealthCare+.";
                notificationService.dispatchNotifications(
                    appointment.getPatient().getPhone(),
                    appointment.getPatient().getUser().getEmail(),
                    patientMsg);
            }

            if (appointment.getDoctor() != null && appointment.getDoctor().getUser() != null) {
                inAppNotificationService.createNotification(appointment.getDoctor().getUser().getUserId(),
                    "Appointment with " + patName + " on " + dateStr + " has been completed.");

                String doctorMsg = "Dr. " + docName + ",\n\n" +
                        "Your appointment with " + patName +
                        " on " + dateStr + " has been marked as completed.\n\n" +
                        "Thank you for your service!";
                notificationService.dispatchNotifications(
                    appointment.getDoctor().getUser().getPhone(),
                    appointment.getDoctor().getUser().getEmail(),
                    doctorMsg);
            }
        } catch (Exception e) {
            logger.error("Could not dispatch completion notifications: {}", e.getMessage(), e);
        }
        return savedAppointment;
    }

    // GET ALL APPOINTMENTS (Admin)
    public List<Appointment> getAllAppointments() {
        return appointmentRepository.findAll();
    }

    // ADMIN: UPDATE APPOINTMENT STATUS
    @Transactional
    public Appointment updateAppointmentStatusByAdmin(Long appointmentId, Appointment.Status newStatus) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        if (newStatus == Appointment.Status.CANCELLED && appointment.getSlot() != null) {
            Slot slot = appointment.getSlot();
            slot.setIsBooked(false);
            slot.setReservedUntil(null);
            slot.setReservedByEmail(null);
            slotRepository.save(slot);
        } else if (newStatus == Appointment.Status.BOOKED && appointment.getSlot() != null
                && appointment.getStatus() == Appointment.Status.CANCELLED) {
            Slot slot = appointment.getSlot();
            int claimed = slotRepository.claimSlotForBooking(slot.getSlotId(), LocalDateTime.now(), SecurityUtils.getCurrentEmail());
            if (claimed == 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot is no longer available to re-open this appointment");
            }
            slot.setIsBooked(true);
        }

        appointment.setStatus(newStatus);
        return appointmentRepository.save(appointment);
    }

    // GET UPCOMING APPOINTMENTS (Doctor)
    public List<Appointment> getUpcomingAppointments(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        String ownerEmail = doctor.getUser() != null ? doctor.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You can only view your own upcoming appointments.");
        return appointmentRepository.findByDoctor_DoctorIdAndStatusAndSlot_SlotDateGreaterThanEqual(
            doctorId,
            Appointment.Status.BOOKED,
            LocalDate.now()
        );
    }

    // RESCHEDULE APPOINTMENT
    @Transactional
    public Appointment rescheduleAppointment(Long appointmentId, Long newSlotId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));

        validateAppointmentAccess(appointment, "reschedule");

        if (appointment.getStatus() != Appointment.Status.BOOKED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only booked appointments can be rescheduled");
        }

        Slot newSlot = slotRepository.findById(newSlotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "New slot not found"));

        if (appointment.getDoctor() != null && newSlot.getDoctor() != null
                && !appointment.getDoctor().getDoctorId().equals(newSlot.getDoctor().getDoctorId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New slot must belong to the same doctor");
        }

        LocalDateTime now = LocalDateTime.now();
        if (newSlot.getSlotDate() != null && newSlot.getStartTime() != null
                && LocalDateTime.of(newSlot.getSlotDate(), newSlot.getStartTime()).isBefore(now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot reschedule to a past slot");
        }

        if (Boolean.TRUE.equals(newSlot.getIsBooked())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "New slot is already booked");
        }

        int claimed = slotRepository.claimSlotForBooking(newSlotId, now, SecurityUtils.getCurrentEmail());
        if (claimed == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "New slot is already booked or reserved by another patient");
        }

        // Free old slot
        Slot oldSlot = appointment.getSlot();
        if (oldSlot != null) {
            oldSlot.setIsBooked(false);
            oldSlot.setReservedUntil(null);
            oldSlot.setReservedByEmail(null);
            slotRepository.save(oldSlot);
        }

        newSlot.setIsBooked(true);
        newSlot.setReservedUntil(null);
        newSlot.setReservedByEmail(null);

        appointment.setSlot(newSlot);
        Appointment savedAppointment = appointmentRepository.save(appointment);

        try {
            String docName = appointment.getDoctor() != null && appointment.getDoctor().getUser() != null ? appointment.getDoctor().getUser().getName() : "Doctor";
            String patName = appointment.getPatient() != null ? appointment.getPatient().getName() : "Patient";
            String prevDate = oldSlot != null ? oldSlot.getSlotDate() + " at " + oldSlot.getStartTime() : "previous date";
            String newDate = newSlot.getSlotDate() + " at " + newSlot.getStartTime() + " - " + newSlot.getEndTime();

            if (appointment.getPatient() != null && appointment.getPatient().getUser() != null) {
                String patientMsg = "Dear " + patName + ",\n\n" +
                        "Your appointment with Dr. " + docName + " has been rescheduled.\n\n" +
                        "📅 Previous: " + prevDate + "\n" +
                        "📅 New: " + newDate + "\n\n" +
                        "Thank you for choosing HealthCare+.";
                notificationService.dispatchNotifications(
                    appointment.getPatient().getPhone(),
                    appointment.getPatient().getUser().getEmail(),
                    patientMsg);
                inAppNotificationService.createNotification(appointment.getPatient().getUser().getUserId(),
                    "Your appointment with Dr. " + docName + " has been rescheduled to " + newSlot.getSlotDate() + " at " + newSlot.getStartTime() + ".");
            }

            if (appointment.getDoctor() != null && appointment.getDoctor().getUser() != null) {
                String doctorMsg = "Dr. " + docName + ",\n\n" +
                        "An appointment with " + patName + " has been rescheduled.\n\n" +
                        "📅 Previous: " + prevDate + "\n" +
                        "📅 New: " + newDate;
                notificationService.dispatchNotifications(
                    appointment.getDoctor().getUser().getPhone(),
                    appointment.getDoctor().getUser().getEmail(),
                    doctorMsg);
                inAppNotificationService.createNotification(appointment.getDoctor().getUser().getUserId(),
                    "Appointment with " + patName + " has been rescheduled to " + newSlot.getSlotDate() + " at " + newSlot.getStartTime() + ".");
            }
        } catch (Exception e) {
            logger.error("Could not dispatch reschedule notifications: {}", e.getMessage(), e);
        }

        return savedAppointment;
    }

    // UPDATE MEETING URL (Video Consultation)
    public Appointment updateMeetingUrl(Long appointmentId, String meetingUrl) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
        validateDoctorOrAdminAccess(appointment, "update meeting");
        appointment.setMeetingUrl(meetingUrl);
        return appointmentRepository.save(appointment);
    }

    // UPDATE SUMMARY (Clinical / AI Generated)
    public Appointment updateSummary(Long appointmentId, String summary) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
        validateDoctorOrAdminAccess(appointment, "update summary");
        appointment.setSummary(summary);
        return appointmentRepository.save(appointment);
    }
}
