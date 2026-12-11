package com.healthcare.healthcare_system.controller;

import com.healthcare.healthcare_system.dto.AdminDoctorCreateRequest;
import com.healthcare.healthcare_system.dto.DoctorDTO;
import com.healthcare.healthcare_system.dto.DoctorUpdateRequest;
import com.healthcare.healthcare_system.entity.Doctor;
import com.healthcare.healthcare_system.service.DoctorService;
import com.healthcare.healthcare_system.util.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Doctors", description = "Doctor profiles, filtering, and admin approval/rejection")
@RestController
@RequestMapping("/doctor")
public class DoctorController {

    @Autowired
    private DoctorService doctorService;

    private boolean canSeeContact(Doctor d) {
        if (SecurityUtils.isAdmin()) return true;
        String currentEmail = SecurityUtils.getCurrentEmail();
        return currentEmail != null && d.getUser() != null && currentEmail.equalsIgnoreCase(d.getUser().getEmail());
    }

    // Admin: Add doctor
    @PostMapping
    public DoctorDTO addDoctor(@Valid @RequestBody AdminDoctorCreateRequest request) {
        return DoctorDTO.fromEntity(doctorService.createDoctorByAdmin(request), true);
    }

    // Get all doctors (Admin sees all; public/patients see approved & active only without private contact info)
    @GetMapping
    public List<DoctorDTO> getAllDoctors() {
        boolean isAdmin = SecurityUtils.isAdmin();
        return doctorService.getAllDoctors().stream()
                .map(d -> DoctorDTO.fromEntity(d, isAdmin))
                .toList();
    }

    // Update doctor
    @PutMapping("/{id}")
    public DoctorDTO update(@PathVariable Long id, @RequestBody DoctorUpdateRequest request) {
        Doctor updated = doctorService.updateDoctor(id, request);
        return DoctorDTO.fromEntity(updated, canSeeContact(updated));
    }

    // Get doctor by specialization
    @GetMapping("/specialization/{specializationId}")
    public List<DoctorDTO> getDoctorsBySpecialization(@PathVariable Long specializationId) {
        boolean isAdmin = SecurityUtils.isAdmin();
        return doctorService.getDoctorsBySpecialization(specializationId).stream()
                .map(d -> DoctorDTO.fromEntity(d, isAdmin))
                .toList();
    }

    // Get doctor by hospital
    @GetMapping("/hospital/{hospitalId}")
    public List<DoctorDTO> getDoctorsByHospital(@PathVariable Long hospitalId) {
        boolean isAdmin = SecurityUtils.isAdmin();
        return doctorService.getDoctorsByHospital(hospitalId).stream()
                .map(d -> DoctorDTO.fromEntity(d, isAdmin))
                .toList();
    }

    // Admin approve doctor
    @PutMapping("/{id}/approve")
    public DoctorDTO approveDoctor(@PathVariable Long id) {
        return DoctorDTO.fromEntity(doctorService.approveDoctor(id), true);
    }

    // Admin reject doctor
    @PutMapping("/{id}/reject")
    public DoctorDTO rejectDoctor(@PathVariable Long id) {
        return DoctorDTO.fromEntity(doctorService.rejectDoctor(id), true);
    }

    // Admin activate doctor
    @PutMapping("/{id}/activate")
    public DoctorDTO activateDoctor(@PathVariable Long id) {
        return DoctorDTO.fromEntity(doctorService.setDoctorActive(id, true), true);
    }

    // Admin deactivate doctor
    @PutMapping("/{id}/deactivate")
    public DoctorDTO deactivateDoctor(@PathVariable Long id) {
        return DoctorDTO.fromEntity(doctorService.setDoctorActive(id, false), true);
    }

    // Get doctor by ID
    @GetMapping("/{id}")
    public DoctorDTO getDoctorById(@PathVariable Long id) {
        Doctor d = doctorService.getDoctorById(id);
        return DoctorDTO.fromEntity(d, canSeeContact(d));
    }

    // Get doctor by User ID
    @GetMapping("/user/{userId}")
    public DoctorDTO getDoctorByUserId(@PathVariable Long userId) {
        Doctor d = doctorService.getDoctorByUserId(userId);
        return DoctorDTO.fromEntity(d, true);
    }
}
