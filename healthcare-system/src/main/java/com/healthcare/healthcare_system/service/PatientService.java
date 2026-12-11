package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.entity.Patient;
import com.healthcare.healthcare_system.entity.User;
import com.healthcare.healthcare_system.exception.ResourceNotFoundException;
import com.healthcare.healthcare_system.repository.PatientRepository;
import com.healthcare.healthcare_system.repository.UserRepository;
import com.healthcare.healthcare_system.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class PatientService {

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private UserRepository userRepository;

    public List<Patient> getAllPatients() {
        return patientRepository.findAll();
    }

    public Patient getPatientById(Long id) {
        Patient patient = patientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        String ownerEmail = patient.getUser() != null ? patient.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You cannot view another patient's profile.");
        return patient;
    }

    public Patient getPatientByUserId(Long userId) {
        Patient patient = patientRepository.findByUser_UserId(userId)
                .orElseGet(() -> {
                    User user = userRepository.findById(userId)
                            .orElseThrow(() -> new ResourceNotFoundException("User not found for ID: " + userId));
                    SecurityUtils.requireOwnerOrAdmin(user.getEmail(), "Access denied: You cannot access another patient's profile.");
                    if ("PATIENT".equalsIgnoreCase(user.getRole())) {
                        Patient p = new Patient();
                        p.setUser(user);
                        p.setName(user.getName());
                        p.setPhone(user.getPhone());
                        p.setAge(30);
                        p.setGender(Patient.Gender.OTHER);
                        return patientRepository.save(p);
                    } else {
                        throw new ResourceNotFoundException("User with ID " + userId + " is not a patient");
                    }
                });
        String ownerEmail = patient.getUser() != null ? patient.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You cannot access another patient's profile.");
        return patient;
    }

    @Transactional
    public Patient updatePatient(Long id, Patient updated) {
        Patient existing = getPatientById(id);
        if (updated.getName() != null && !updated.getName().trim().isEmpty()) {
            existing.setName(updated.getName().trim());
            if (existing.getUser() != null) {
                existing.getUser().setName(updated.getName().trim());
            }
        }
        if (updated.getPhone() != null) {
            existing.setPhone(updated.getPhone());
            if (existing.getUser() != null) {
                existing.getUser().setPhone(updated.getPhone());
            }
        }
        if (updated.getAge() != null) {
            if (updated.getAge() < 0 || updated.getAge() > 150) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Age must be between 0 and 150");
            }
            existing.setAge(updated.getAge());
        }
        if (updated.getGender() != null) existing.setGender(updated.getGender());
        if (updated.getProfilePicture() != null) existing.setProfilePicture(updated.getProfilePicture());
        return patientRepository.save(existing);
    }
}
