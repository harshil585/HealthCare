package com.healthcare.healthcare_system.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(
    name = "doctor_blocked_dates",
    uniqueConstraints = @UniqueConstraint(name = "uk_doctor_blocked_date", columnNames = {"doctor_id", "blocked_date"})
)
public class DoctorBlockedDate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(name = "blocked_date", nullable = false)
    private LocalDate blockedDate;

    @Column(length = 255)
    private String reason;

    public DoctorBlockedDate() {}

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Doctor getDoctor() {
        return doctor;
    }

    public void setDoctor(Doctor doctor) {
        this.doctor = doctor;
    }

    public LocalDate getBlockedDate() {
        return blockedDate;
    }

    public void setBlockedDate(LocalDate blockedDate) {
        this.blockedDate = blockedDate;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
