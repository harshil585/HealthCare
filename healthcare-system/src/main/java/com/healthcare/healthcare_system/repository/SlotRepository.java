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

    List<Slot> findByDoctor_DoctorIdAndSlotDateBetween(Long doctorId, LocalDate startDate, LocalDate endDate);

    boolean existsByDoctor_DoctorIdAndSlotDate(Long doctorId, LocalDate slotDate);

    @Modifying
    @Query("UPDATE Slot s SET s.reservedUntil = :reservedUntil WHERE s.slotId = :slotId AND s.isBooked = false AND (s.reservedUntil IS NULL OR s.reservedUntil < :now)")
    int reserveSlotAtomically(@Param("slotId") Long slotId, @Param("reservedUntil") LocalDateTime reservedUntil, @Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE Slot s SET s.reservedUntil = :reservedUntil, s.reservedByEmail = :reservedByEmail " +
           "WHERE s.slotId = :slotId AND s.isBooked = false AND (s.reservedUntil IS NULL OR s.reservedUntil < :now OR s.reservedByEmail = :reservedByEmail)")
    int reserveSlotAtomicallyForUser(@Param("slotId") Long slotId,
                                     @Param("reservedUntil") LocalDateTime reservedUntil,
                                     @Param("now") LocalDateTime now,
                                     @Param("reservedByEmail") String reservedByEmail);

    @Modifying
    @Query("UPDATE Slot s SET s.reservedUntil = NULL, s.reservedByEmail = NULL WHERE s.slotId = :slotId AND s.isBooked = false")
    int releaseSlotAtomically(@Param("slotId") Long slotId);

    @Modifying
    @Query("UPDATE Slot s SET s.isBooked = true, s.reservedUntil = NULL, s.reservedByEmail = NULL " +
           "WHERE s.slotId = :slotId AND s.isBooked = false AND " +
           "(s.reservedUntil IS NULL OR s.reservedUntil < :now OR s.reservedByEmail IS NULL OR s.reservedByEmail = :callerEmail)")
    int claimSlotForBooking(@Param("slotId") Long slotId,
                            @Param("now") LocalDateTime now,
                            @Param("callerEmail") String callerEmail);
}
