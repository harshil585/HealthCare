package com.healthcare.healthcare_system.dto;

import com.healthcare.healthcare_system.entity.Slot;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class SlotDTO {
    private Long slotId;
    private LocalDate slotDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private Boolean isBooked;
    private LocalDateTime createdAt;
    private LocalDateTime reservedUntil;
    private Long doctorId;

    public SlotDTO() {}

    public static SlotDTO fromEntity(Slot s) {
        if (s == null) return null;
        SlotDTO dto = new SlotDTO();
        dto.setSlotId(s.getSlotId());
        dto.setSlotDate(s.getSlotDate());
        dto.setStartTime(s.getStartTime());
        dto.setEndTime(s.getEndTime());
        dto.setIsBooked(s.getIsBooked());
        dto.setCreatedAt(s.getCreatedAt());
        dto.setReservedUntil(s.getReservedUntil());
        dto.setDoctorId(s.getDoctor() != null ? s.getDoctor().getDoctorId() : null);
        return dto;
    }

    public Long getSlotId() { return slotId; }
    public void setSlotId(Long slotId) { this.slotId = slotId; }

    public LocalDate getSlotDate() { return slotDate; }
    public void setSlotDate(LocalDate slotDate) { this.slotDate = slotDate; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public Boolean getIsBooked() { return isBooked; }
    public void setIsBooked(Boolean isBooked) { this.isBooked = isBooked; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getReservedUntil() { return reservedUntil; }
    public void setReservedUntil(LocalDateTime reservedUntil) { this.reservedUntil = reservedUntil; }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
}
