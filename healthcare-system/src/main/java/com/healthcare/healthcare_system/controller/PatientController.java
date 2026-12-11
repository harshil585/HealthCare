package com.healthcare.healthcare_system.controller;

import com.healthcare.healthcare_system.dto.PatientDTO;
import com.healthcare.healthcare_system.entity.Patient;
import com.healthcare.healthcare_system.service.PatientService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Patients", description = "View and update patient profiles")
@RestController
@RequestMapping("/patient")
public class PatientController {

    @Autowired
    private PatientService patientService;

    @GetMapping
    public List<PatientDTO> getAllPatients() {
        return patientService.getAllPatients().stream()
                .map(PatientDTO::fromEntity)
                .toList();
    }

    @GetMapping("/{id}")
    public PatientDTO getPatientById(@PathVariable Long id) {
        return PatientDTO.fromEntity(patientService.getPatientById(id));
    }

    @GetMapping("/user/{userId}")
    public PatientDTO getPatientByUserId(@PathVariable Long userId) {
        return PatientDTO.fromEntity(patientService.getPatientByUserId(userId));
    }

    @PutMapping("/{id}")
    public PatientDTO updatePatient(@PathVariable Long id, @RequestBody Patient patient) {
        return PatientDTO.fromEntity(patientService.updatePatient(id, patient));
    }
}
