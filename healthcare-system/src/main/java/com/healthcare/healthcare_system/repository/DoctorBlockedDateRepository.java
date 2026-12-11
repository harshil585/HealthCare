package com.healthcare.healthcare_system.repository;

import com.healthcare.healthcare_system.entity.DoctorBlockedDate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DoctorBlockedDateRepository extends JpaRepository<DoctorBlockedDate, Long> {
    List<DoctorBlockedDate> findByDoctor_DoctorIdOrderByBlockedDateAsc(Long doctorId);
    boolean existsByDoctor_DoctorIdAndBlockedDate(Long doctorId, LocalDate blockedDate);
    Optional<DoctorBlockedDate> findByDoctor_DoctorIdAndBlockedDate(Long doctorId, LocalDate blockedDate);
}
