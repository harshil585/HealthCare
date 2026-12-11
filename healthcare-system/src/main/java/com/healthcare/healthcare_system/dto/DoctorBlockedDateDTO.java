package com.healthcare.healthcare_system.dto;

import com.healthcare.healthcare_system.entity.DoctorBlockedDate;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class DoctorBlockedDateDTO {
    private Long id;
    private Long doctorId;

    @NotNull(message = "Blocked date is required")
    private LocalDate blockedDate;

    private String reason;

    public DoctorBlockedDateDTO() {}

    public static DoctorBlockedDateDTO fromEntity(DoctorBlockedDate entity) {
        if (entity == null) return null;
        DoctorBlockedDateDTO dto = new DoctorBlockedDateDTO();
        dto.setId(entity.getId());
        dto.setDoctorId(entity.getDoctor() != null ? entity.getDoctor().getDoctorId() : null);
        dto.setBlockedDate(entity.getBlockedDate());
        dto.setReason(entity.getReason());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

    public LocalDate getBlockedDate() { return blockedDate; }
    public void setBlockedDate(LocalDate blockedDate) { this.blockedDate = blockedDate; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
