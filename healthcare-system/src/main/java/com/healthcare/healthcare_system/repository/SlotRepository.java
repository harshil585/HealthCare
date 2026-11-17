package com.healthcare.healthcare_system.repository;

import com.healthcare.healthcare_system.entity.Slot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    List<Slot> findByDoctor_DoctorId(Long doctorId);

    List<Slot> findByDoctor_DoctorIdAndIsBookedFalse(Long doctorId);

    List<Slot> findByDoctor_DoctorIdAndSlotDate(Long doctorId, LocalDate slotDate);

    boolean existsByDoctor_DoctorIdAndSlotDate(Long doctorId, LocalDate slotDate);

    /**
     * Atomically reserves a slot if and only if:
     * 1. It is not currently booked (isBooked = false)
     * 2. Its reservation is either null or has already expired (reservedUntil < :now)
     *
     * Returns 1 if the reservation succeeded, or 0 if the slot was already reserved/booked by another patient.
     */
    @Modifying
    @Query("UPDATE Slot s SET s.reservedUntil = :reservedUntil WHERE s.slotId = :slotId AND s.isBooked = false AND (s.reservedUntil IS NULL OR s.reservedUntil < :now)")
    int reserveSlotAtomically(@Param("slotId") Long slotId, @Param("reservedUntil") LocalDateTime reservedUntil, @Param("now") LocalDateTime now);

    /**
     * Atomically releases a slot's hold/reservation if the slot is not already booked.
     */
    @Modifying
    @Query("UPDATE Slot s SET s.reservedUntil = NULL WHERE s.slotId = :slotId AND s.isBooked = false")
    int releaseSlotAtomically(@Param("slotId") Long slotId);
}
