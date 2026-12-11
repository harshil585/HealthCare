package com.healthcare.healthcare_system.dto;

import com.healthcare.healthcare_system.entity.Appointment;
import java.time.LocalDateTime;

public class AppointmentDTO {
    private Long appointmentId;
    private String status;
    private LocalDateTime createdAt;
    private PatientDTO patient;
    private DoctorDTO doctor;
    private SlotDTO slot;
    private String meetingUrl;
    private String summary;
    private String symptoms;
    private String medicalHistoryPdf;

    public AppointmentDTO() {}

    public static AppointmentDTO fromEntity(Appointment a) {
        if (a == null) return null;
        AppointmentDTO dto = new AppointmentDTO();
        dto.setAppointmentId(a.getAppointmentId());
        dto.setStatus(a.getStatus() != null ? a.getStatus().name() : null);
        dto.setCreatedAt(a.getCreatedAt());
        dto.setPatient(PatientDTO.fromEntity(a.getPatient()));
        dto.setDoctor(DoctorDTO.fromEntity(a.getDoctor(), false));
        dto.setSlot(SlotDTO.fromEntity(a.getSlot()));
        dto.setMeetingUrl(a.getMeetingUrl());
        dto.setSummary(a.getSummary());
        dto.setSymptoms(a.getSymptoms());
        dto.setMedicalHistoryPdf(a.getMedicalHistoryPdf());
        return dto;
    }

    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public PatientDTO getPatient() { return patient; }
    public void setPatient(PatientDTO patient) { this.patient = patient; }

    public DoctorDTO getDoctor() { return doctor; }
    public void setDoctor(DoctorDTO doctor) { this.doctor = doctor; }

    public SlotDTO getSlot() { return slot; }
    public void setSlot(SlotDTO slot) { this.slot = slot; }

    public String getMeetingUrl() { return meetingUrl; }
    public void setMeetingUrl(String meetingUrl) { this.meetingUrl = meetingUrl; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getSymptoms() { return symptoms; }
    public void setSymptoms(String symptoms) { this.symptoms = symptoms; }

    public String getMedicalHistoryPdf() { return medicalHistoryPdf; }
    public void setMedicalHistoryPdf(String medicalHistoryPdf) { this.medicalHistoryPdf = medicalHistoryPdf; }
}
