package com.healthcare.healthcare_system.dto;

import com.healthcare.healthcare_system.entity.DoctorAvailability;
import java.time.LocalTime;

public class DoctorAvailabilityDTO {
    private Long id;
    private Long doctorId;
    private String dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer slotDurationMinutes;
    private LocalTime breakStartTime;
    private LocalTime breakEndTime;
    private Boolean isActive;

    public DoctorAvailabilityDTO() {}

    public static DoctorAvailabilityDTO fromEntity(DoctorAvailability a) {
        if (a == null) return null;
        DoctorAvailabilityDTO dto = new DoctorAvailabilityDTO();
        dto.setId(a.getId());
        dto.setDoctorId(a.getDoctor() != null ? a.getDoctor().getDoctorId() : null);
        dto.setDayOfWeek(a.getDayOfWeek());
        dto.setStartTime(a.getStartTime());
        dto.setEndTime(a.getEndTime());
        dto.setSlotDurationMinutes(a.getSlotDurationMinutes());
        dto.setBreakStartTime(a.getBreakStartTime());
        dto.setBreakEndTime(a.getBreakEndTime());
        dto.setIsActive(a.getIsActive());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

    public String getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(String dayOfWeek) { this.dayOfWeek = dayOfWeek; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public Integer getSlotDurationMinutes() { return slotDurationMinutes; }
    public void setSlotDurationMinutes(Integer slotDurationMinutes) { this.slotDurationMinutes = slotDurationMinutes; }

    public LocalTime getBreakStartTime() { return breakStartTime; }
    public void setBreakStartTime(LocalTime breakStartTime) { this.breakStartTime = breakStartTime; }

    public LocalTime getBreakEndTime() { return breakEndTime; }
    public void setBreakEndTime(LocalTime breakEndTime) { this.breakEndTime = breakEndTime; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
}
