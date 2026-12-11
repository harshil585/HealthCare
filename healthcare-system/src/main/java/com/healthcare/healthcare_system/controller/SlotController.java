package com.healthcare.healthcare_system.controller;

import com.healthcare.healthcare_system.dto.DoctorAvailabilityDTO;
import com.healthcare.healthcare_system.dto.DoctorBlockedDateDTO;
import com.healthcare.healthcare_system.dto.SlotDTO;
import com.healthcare.healthcare_system.entity.DoctorAvailability;
import com.healthcare.healthcare_system.entity.Slot;
import com.healthcare.healthcare_system.service.SlotService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Tag(name = "Slots", description = "Create, update and query doctor appointment slots")
@RestController
@RequestMapping("/slot")
public class SlotController {

    @Autowired
    private SlotService slotService;

    // CREATE SLOT
    @PostMapping
    public SlotDTO createSlot(@RequestParam Long doctorId, @RequestBody Slot slot) {
        return SlotDTO.fromEntity(slotService.createSlot(doctorId, slot));
    }

    // GET ALL SLOTS
    @GetMapping("/doctor/{doctorId}")
    public List<SlotDTO> getSlots(@PathVariable Long doctorId) {
        return slotService.getSlotsByDoctor(doctorId).stream()
                .map(SlotDTO::fromEntity)
                .toList();
    }

    // GET AVAILABLE SLOTS
    @GetMapping("/available/{doctorId}")
    public List<SlotDTO> getAvailableSlots(@PathVariable Long doctorId) {
        return slotService.getAvailableSlots(doctorId).stream()
                .map(SlotDTO::fromEntity)
                .toList();
    }

    // GET AVAILABLE SLOTS BY DATE
    @GetMapping("/available/{doctorId}/date")
    public List<SlotDTO> getAvailableSlotsByDate(
            @PathVariable Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return slotService.getAvailableSlotsByDate(doctorId, date).stream()
                .map(SlotDTO::fromEntity)
                .toList();
    }

    // CREATE BULK SLOTS
    @PostMapping("/batch")
    public List<SlotDTO> createBulkSlots(
            @RequestParam Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime shiftStart) {
        return slotService.createBulkSlots(doctorId, date, shiftStart).stream()
                .map(SlotDTO::fromEntity)
                .toList();
    }

    // UPDATE SLOT
    @PutMapping("/{id}")
    public SlotDTO updateSlot(@PathVariable Long id, @RequestBody Slot slot) {
        return SlotDTO.fromEntity(slotService.updateSlot(id, slot));
    }

    // RESERVE SLOT (Lock for 3 mins)
    @PostMapping("/{id}/reserve")
    public SlotDTO reserveSlot(@PathVariable Long id) {
        return SlotDTO.fromEntity(slotService.reserveSlot(id));
    }

    // RELEASE SLOT
    @PostMapping("/{id}/release")
    public SlotDTO releaseSlot(@PathVariable Long id) {
        return SlotDTO.fromEntity(slotService.releaseSlot(id));
    }

    // DELETE SLOT
    @DeleteMapping("/{id}")
    public void deleteSlot(@PathVariable Long id) {
        slotService.deleteSlot(id);
    }

    // GET RECURRING AVAILABILITY TEMPLATES
    @GetMapping("/availability/doctor/{doctorId}")
    public List<DoctorAvailabilityDTO> getAvailabilities(@PathVariable Long doctorId) {
        return slotService.getAvailabilities(doctorId).stream()
                .map(DoctorAvailabilityDTO::fromEntity)
                .toList();
    }

    // SAVE OR UPDATE RECURRING AVAILABILITY TEMPLATE
    @PostMapping("/availability/doctor/{doctorId}")
    public DoctorAvailabilityDTO saveAvailability(@PathVariable Long doctorId, @RequestBody DoctorAvailability availability) {
        return DoctorAvailabilityDTO.fromEntity(slotService.saveAvailability(doctorId, availability));
    }

    // DELETE RECURRING AVAILABILITY TEMPLATE
    @DeleteMapping("/availability/{availabilityId}")
    public void deleteAvailability(@PathVariable Long availabilityId) {
        slotService.deleteAvailability(availabilityId);
    }

    // MANUALLY SEED SLOTS FOR THE NEXT N DAYS BASED ON ACTIVE TEMPLATES
    @PostMapping("/availability/doctor/{doctorId}/generate")
    public void seedSlots(@PathVariable Long doctorId, @RequestParam(defaultValue = "30") int daysLimit) {
        slotService.seedSlotsForNextDays(doctorId, daysLimit);
    }

    // GET BLOCKED / UNAVAILABLE DATES FOR DOCTOR
    @GetMapping("/blocked-dates/doctor/{doctorId}")
    public List<DoctorBlockedDateDTO> getBlockedDates(@PathVariable Long doctorId) {
        return slotService.getBlockedDates(doctorId).stream()
                .map(DoctorBlockedDateDTO::fromEntity)
                .toList();
    }

    // ADD BLOCKED / HOLIDAY DATE FOR DOCTOR (Deletes open unbooked slots on that date)
    @PostMapping("/blocked-dates/doctor/{doctorId}")
    public DoctorBlockedDateDTO addBlockedDate(@PathVariable Long doctorId, @Valid @RequestBody DoctorBlockedDateDTO request) {
        return DoctorBlockedDateDTO.fromEntity(slotService.addBlockedDate(doctorId, request.getBlockedDate(), request.getReason()));
    }

    // REMOVE BLOCKED DATE FOR DOCTOR
    @DeleteMapping("/blocked-dates/{blockedDateId}")
    public void deleteBlockedDate(@PathVariable Long blockedDateId) {
        slotService.deleteBlockedDate(blockedDateId);
    }
}
