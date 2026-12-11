package com.healthcare.healthcare_system.controller;

import com.healthcare.healthcare_system.dto.AppointmentDTO;
import com.healthcare.healthcare_system.entity.Appointment;
import com.healthcare.healthcare_system.service.AppointmentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Tag(name = "Appointments", description = "Book, cancel, complete, and reschedule appointments")
@RestController
@RequestMapping("/appointment")
public class AppointmentController {

    @Autowired
    private AppointmentService appointmentService;

    // BOOK
    @PostMapping("/book")
    public AppointmentDTO book(@RequestParam Long patientId,
                               @RequestParam Long doctorId,
                               @RequestParam Long slotId,
                               @RequestParam(required = false) String symptoms,
                               @RequestParam(required = false) String medicalHistoryPdf) {

        return AppointmentDTO.fromEntity(appointmentService.bookAppointment(patientId, doctorId, slotId, symptoms, medicalHistoryPdf));
    }

    // CANCEL
    @DeleteMapping("/{id}")
    public AppointmentDTO cancel(@PathVariable Long id) {
        return AppointmentDTO.fromEntity(appointmentService.cancelAppointment(id));
    }

    // VIEW PATIENT
    @GetMapping("/patient/{patientId}")
    public List<AppointmentDTO> getPatient(@PathVariable Long patientId) {
        return appointmentService.getPatientAppointments(patientId).stream()
                .map(AppointmentDTO::fromEntity)
                .toList();
    }

    // VIEW DOCTOR
    @GetMapping("/doctor/{doctorId}")
    public List<AppointmentDTO> getDoctor(@PathVariable Long doctorId) {
        return appointmentService.getDoctorAppointments(doctorId).stream()
                .map(AppointmentDTO::fromEntity)
                .toList();
    }

    // COMPLETE
    @PutMapping("/{id}/complete")
    public AppointmentDTO complete(@PathVariable Long id) {
        return AppointmentDTO.fromEntity(appointmentService.completeAppointment(id));
    }

    // VIEW ALL (ADMIN)
    @GetMapping
    public List<AppointmentDTO> getAllAppointments() {
        return appointmentService.getAllAppointments().stream()
                .map(AppointmentDTO::fromEntity)
                .toList();
    }

    // ADMIN STATUS UPDATE
    @PutMapping("/{id}/status")
    public AppointmentDTO updateStatus(@PathVariable Long id, @RequestParam String status) {
        Appointment.Status parsed;
        try {
            parsed = Appointment.Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid appointment status: " + status);
        }
        return AppointmentDTO.fromEntity(appointmentService.updateAppointmentStatusByAdmin(id, parsed));
    }

    // VIEW UPCOMING (DOCTOR)
    @GetMapping("/doctor/{doctorId}/upcoming")
    public List<AppointmentDTO> getUpcomingAppointments(@PathVariable Long doctorId) {
        return appointmentService.getUpcomingAppointments(doctorId).stream()
                .map(AppointmentDTO::fromEntity)
                .toList();
    }

    // RESCHEDULE
    @PutMapping("/{id}/reschedule")
    public AppointmentDTO reschedule(
            @PathVariable Long id,
            @RequestParam Long newSlotId) {
        return AppointmentDTO.fromEntity(appointmentService.rescheduleAppointment(id, newSlotId));
    }

    // UPDATE MEETING URL
    @PutMapping("/{id}/meeting")
    public AppointmentDTO updateMeetingUrl(@PathVariable Long id, @RequestParam String meetingUrl) {
        return AppointmentDTO.fromEntity(appointmentService.updateMeetingUrl(id, meetingUrl));
    }

    // UPDATE SUMMARY
    @PutMapping("/{id}/summary")
    public AppointmentDTO updateSummary(@PathVariable Long id, @RequestBody String summary) {
        return AppointmentDTO.fromEntity(appointmentService.updateSummary(id, summary));
    }
}
