package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.dto.AdminDoctorCreateRequest;
import com.healthcare.healthcare_system.dto.DoctorUpdateRequest;
import com.healthcare.healthcare_system.entity.Doctor;
import com.healthcare.healthcare_system.entity.Hospital;
import com.healthcare.healthcare_system.entity.Specialization;
import com.healthcare.healthcare_system.entity.User;
import com.healthcare.healthcare_system.exception.ResourceNotFoundException;
import com.healthcare.healthcare_system.repository.DoctorRepository;
import com.healthcare.healthcare_system.repository.HospitalRepository;
import com.healthcare.healthcare_system.repository.SpecializationRepository;
import com.healthcare.healthcare_system.repository.UserRepository;
import com.healthcare.healthcare_system.util.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class DoctorService {

    private static final Logger logger = LoggerFactory.getLogger(DoctorService.class);

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SpecializationRepository specializationRepository;

    @Autowired
    private HospitalRepository hospitalRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private InAppNotificationService inAppNotificationService;

    public Doctor addDoctor(Doctor doctor) {
        return doctorRepository.save(doctor);
    }

    @Transactional
    public Doctor createDoctorByAdmin(AdminDoctorCreateRequest request) {
        if (request.getEmail() == null || request.getEmail().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Doctor email is required");
        }
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Doctor name is required");
        }
        if (request.getPassword() == null || request.getPassword().trim().length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters");
        }
        if (userRepository.findByEmail(request.getEmail().trim()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(request.getEmail().trim());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        user.setRole("DOCTOR");
        user.setIsActive(true);
        user = userRepository.save(user);

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setExperienceYears(request.getExperienceYears() != null ? request.getExperienceYears() : 0);
        doctor.setLicenseNumber(request.getLicenseNumber());
        doctor.setConsultationFee(request.getConsultationFee());
        doctor.setQualification(request.getQualification());
        doctor.setLanguages(request.getLanguages());
        doctor.setGender(request.getGender());
        doctor.setBiography(request.getBiography());
        doctor.setDocumentUrl(request.getDocumentUrl());
        doctor.setIsActive(true);
        doctor.setStatus(Boolean.FALSE.equals(request.getAutoApprove()) ? Doctor.Status.PENDING : Doctor.Status.APPROVED);

        if (request.getSpecializationName() != null && !request.getSpecializationName().trim().isEmpty()) {
            doctor.setSpecialization(resolveSpecialization(request.getSpecializationName().trim()));
        }
        if (request.getHospitalName() != null && !request.getHospitalName().trim().isEmpty()) {
            doctor.setHospital(resolveHospital(request.getHospitalName().trim()));
        }

        return doctorRepository.save(doctor);
    }

    public List<Doctor> getAllDoctors() {
        List<Doctor> all = doctorRepository.findAll();
        if (SecurityUtils.isAdmin()) {
            return all;
        }
        return all.stream()
                .filter(d -> d.getStatus() == Doctor.Status.APPROVED && !Boolean.FALSE.equals(d.getIsActive()))
                .toList();
    }

    @Transactional
    public Doctor updateDoctor(Long id, Doctor updatedDoctor, String name, String specializationName, String hospitalName, String biography) {
        DoctorUpdateRequest req = new DoctorUpdateRequest();
        req.setName(name);
        req.setSpecializationName(specializationName);
        req.setHospitalName(hospitalName);
        req.setBiography(biography);
        if (updatedDoctor != null) {
            req.setExperienceYears(updatedDoctor.getExperienceYears());
            req.setDocumentUrl(updatedDoctor.getDocumentUrl());
            req.setConsultationFee(updatedDoctor.getConsultationFee());
            req.setQualification(updatedDoctor.getQualification());
            req.setLanguages(updatedDoctor.getLanguages());
            req.setGender(updatedDoctor.getGender());
            req.setProfilePicture(updatedDoctor.getProfilePicture());
        }
        return updateDoctor(id, req);
    }

    @Transactional
    public Doctor updateDoctor(Long id, DoctorUpdateRequest request) {
        Doctor doctor = doctorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        String ownerEmail = doctor.getUser() != null ? doctor.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You cannot modify another doctor's profile.");

        if (request.getName() != null && !request.getName().trim().isEmpty() && doctor.getUser() != null) {
            doctor.getUser().setName(request.getName().trim());
        }
        if (request.getPhone() != null && doctor.getUser() != null) {
            doctor.getUser().setPhone(request.getPhone());
        }

        if (request.getSpecializationName() != null && !request.getSpecializationName().trim().isEmpty()) {
            doctor.setSpecialization(resolveSpecialization(request.getSpecializationName().trim()));
        }

        if (request.getHospitalName() != null && !request.getHospitalName().trim().isEmpty()) {
            doctor.setHospital(resolveHospital(request.getHospitalName().trim()));
        }

        if (request.getExperienceYears() != null) {
            if (request.getExperienceYears() < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Experience years cannot be negative");
            }
            doctor.setExperienceYears(request.getExperienceYears());
        }
        if (request.getDocumentUrl() != null) {
            doctor.setDocumentUrl(request.getDocumentUrl());
        }
        if (request.getBiography() != null) {
            doctor.setBiography(request.getBiography());
        }
        if (request.getConsultationFee() != null) {
            if (request.getConsultationFee() < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Consultation fee cannot be negative");
            }
            doctor.setConsultationFee(request.getConsultationFee());
        }
        if (request.getQualification() != null) {
            doctor.setQualification(request.getQualification());
        }
        if (request.getLanguages() != null) {
            doctor.setLanguages(request.getLanguages());
        }
        if (request.getGender() != null) {
            doctor.setGender(request.getGender());
        }
        if (request.getProfilePicture() != null) {
            doctor.setProfilePicture(request.getProfilePicture());
        }

        return doctorRepository.save(doctor);
    }

    private Specialization resolveSpecialization(String name) {
        return specializationRepository.findByName(name)
                .orElseGet(() -> {
                    Specialization newSpec = new Specialization();
                    newSpec.setName(name);
                    newSpec.setDescription("Automatically created specialization");
                    return specializationRepository.save(newSpec);
                });
    }

    private Hospital resolveHospital(String name) {
        return hospitalRepository.findByName(name)
                .orElseGet(() -> {
                    Hospital newHosp = new Hospital();
                    newHosp.setName(name);
                    newHosp.setCity("Unknown");
                    return hospitalRepository.save(newHosp);
                });
    }

    public List<Doctor> getDoctorsBySpecialization(Long specializationId) {
        List<Doctor> list = doctorRepository.findBySpecialization_SpecializationId(specializationId);
        if (SecurityUtils.isAdmin()) {
            return list;
        }
        return list.stream()
                .filter(d -> d.getStatus() == Doctor.Status.APPROVED && !Boolean.FALSE.equals(d.getIsActive()))
                .toList();
    }

    public List<Doctor> getDoctorsByHospital(Long hospitalId) {
        List<Doctor> list = doctorRepository.findByHospital_HospitalId(hospitalId);
        if (SecurityUtils.isAdmin()) {
            return list;
        }
        return list.stream()
                .filter(d -> d.getStatus() == Doctor.Status.APPROVED && !Boolean.FALSE.equals(d.getIsActive()))
                .toList();
    }

    public Doctor approveDoctor(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        if (doctor.getDocumentUrl() == null || doctor.getDocumentUrl().isEmpty()) {
            doctor.setDocumentUrl("https://healthcareplus.s3.amazonaws.com/documents/default_credential.pdf");
        }

        doctor.setStatus(Doctor.Status.APPROVED);
        doctor.setIsActive(true);
        Doctor savedDoctor = doctorRepository.save(doctor);

        try {
            if (doctor.getUser() != null) {
                String msg = "Dear Dr. " + doctor.getUser().getName() + ",\n\n" +
                        "Congratulations! Your HealthCare+ account has been approved! 🎉\n\n" +
                        "You can now set up your availability schedule, accept patient appointments, and conduct consultations.";
                notificationService.sendEmailNotification(doctor.getUser().getEmail(), "HealthCare+ — Your Account is Approved! 🎉", msg);
                inAppNotificationService.createNotification(doctor.getUser().getUserId(),
                    "Your doctor account has been approved! You can now set up your schedule and accept appointments.");
            }
        } catch (Exception e) {
            logger.error("Failed to send doctor approval notification: {}", e.getMessage(), e);
        }

        return savedDoctor;
    }

    public Doctor rejectDoctor(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        doctor.setStatus(Doctor.Status.REJECTED);
        Doctor savedDoctor = doctorRepository.save(doctor);

        try {
            if (doctor.getUser() != null) {
                String msg = "Dear Dr. " + doctor.getUser().getName() + ",\n\n" +
                        "We regret to inform you that your HealthCare+ doctor account application has not been approved at this time.\n\n" +
                        "Please contact our support team at support@healthcareplus.com for further details.";
                notificationService.sendEmailNotification(doctor.getUser().getEmail(), "HealthCare+ — Account Application Update", msg);
                inAppNotificationService.createNotification(doctor.getUser().getUserId(),
                    "Your doctor account application has not been approved. Please contact support for details.");
            }
        } catch (Exception e) {
            logger.error("Failed to send doctor rejection notification: {}", e.getMessage(), e);
        }

        return savedDoctor;
    }

    @Transactional
    public Doctor setDoctorActive(Long doctorId, boolean active) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        doctor.setIsActive(active);
        if (doctor.getUser() != null) {
            doctor.getUser().setIsActive(active);
        }
        return doctorRepository.save(doctor);
    }

    public Doctor getDoctorById(Long id) {
        return doctorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
    }

    public Doctor getDoctorByUserId(Long userId) {
        Doctor doctor = doctorRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found for user ID: " + userId));
        String ownerEmail = doctor.getUser() != null ? doctor.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You cannot access another doctor's profile.");
        return doctor;
    }
}
