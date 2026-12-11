package com.healthcare.healthcare_system.dto;

import com.healthcare.healthcare_system.entity.Doctor;
import com.healthcare.healthcare_system.entity.Hospital;
import com.healthcare.healthcare_system.entity.Specialization;

public class DoctorDTO {
    private Long doctorId;
    private UserDTO user;
    private Specialization specialization;
    private Hospital hospital;
    private Integer experienceYears;
    private String licenseNumber;
    private String documentUrl;
    private String biography;
    private String status;
    private Boolean isActive;
    private Integer consultationFee;
    private String languages;
    private String qualification;
    private String gender;
    private String profilePicture;
    private Double averageRating;
    private Integer reviewCount;

    public DoctorDTO() {}

    public static DoctorDTO fromEntity(Doctor d) {
        return fromEntity(d, true);
    }

    public static DoctorDTO fromEntity(Doctor d, boolean includeContact) {
        if (d == null) return null;
        DoctorDTO dto = new DoctorDTO();
        dto.setDoctorId(d.getDoctorId());
        if (d.getUser() != null) {
            UserDTO userDto = new UserDTO(d.getUser());
            if (!includeContact) {
                userDto.setEmail(null);
                userDto.setPhone(null);
            }
            dto.setUser(userDto);
        }
        dto.setSpecialization(d.getSpecialization());
        dto.setHospital(d.getHospital());
        dto.setExperienceYears(d.getExperienceYears());
        dto.setLicenseNumber(d.getLicenseNumber());
        dto.setDocumentUrl(d.getDocumentUrl());
        dto.setBiography(d.getBiography());
        dto.setStatus(d.getStatus() != null ? d.getStatus().name() : null);
        dto.setIsActive(d.getIsActive());
        dto.setConsultationFee(d.getConsultationFee());
        dto.setLanguages(d.getLanguages());
        dto.setQualification(d.getQualification());
        dto.setGender(d.getGender());
        dto.setProfilePicture(d.getProfilePicture());
        dto.setAverageRating(d.getAverageRating());
        dto.setReviewCount(d.getReviewCount());
        return dto;
    }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

    public UserDTO getUser() { return user; }
    public void setUser(UserDTO user) { this.user = user; }

    public Specialization getSpecialization() { return specialization; }
    public void setSpecialization(Specialization specialization) { this.specialization = specialization; }

    public Hospital getHospital() { return hospital; }
    public void setHospital(Hospital hospital) { this.hospital = hospital; }

    public Integer getExperienceYears() { return experienceYears; }
    public void setExperienceYears(Integer experienceYears) { this.experienceYears = experienceYears; }

    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String licenseNumber) { this.licenseNumber = licenseNumber; }

    public String getDocumentUrl() { return documentUrl; }
    public void setDocumentUrl(String documentUrl) { this.documentUrl = documentUrl; }

    public String getBiography() { return biography; }
    public void setBiography(String biography) { this.biography = biography; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public Integer getConsultationFee() { return consultationFee; }
    public void setConsultationFee(Integer consultationFee) { this.consultationFee = consultationFee; }

    public String getLanguages() { return languages; }
    public void setLanguages(String languages) { this.languages = languages; }

    public String getQualification() { return qualification; }
    public void setQualification(String qualification) { this.qualification = qualification; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getProfilePicture() { return profilePicture; }
    public void setProfilePicture(String profilePicture) { this.profilePicture = profilePicture; }

    public Double getAverageRating() { return averageRating; }
    public void setAverageRating(Double averageRating) { this.averageRating = averageRating; }

    public Integer getReviewCount() { return reviewCount; }
    public void setReviewCount(Integer reviewCount) { this.reviewCount = reviewCount; }
}
