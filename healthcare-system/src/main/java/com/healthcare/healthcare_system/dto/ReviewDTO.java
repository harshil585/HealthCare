package com.healthcare.healthcare_system.dto;

import com.healthcare.healthcare_system.entity.Review;
import java.time.LocalDateTime;

public class ReviewDTO {
    private Long reviewId;
    private PatientDTO patient;
    private DoctorDTO doctor;
    private Integer rating;
    private String reviewText;
    private LocalDateTime createdAt;

    public ReviewDTO() {}

    public static ReviewDTO fromEntity(Review r) {
        if (r == null) return null;
        ReviewDTO dto = new ReviewDTO();
        dto.setReviewId(r.getReviewId());
        if (r.getPatient() != null) {
            PatientDTO p = PatientDTO.fromEntity(r.getPatient());
            // Do not expose patient contact details on doctor reviews
            if (p != null) {
                p.setPhone(null);
                if (p.getUser() != null) {
                    p.getUser().setEmail(null);
                    p.getUser().setPhone(null);
                }
            }
            dto.setPatient(p);
        }
        dto.setDoctor(DoctorDTO.fromEntity(r.getDoctor(), false));
        dto.setRating(r.getRating());
        dto.setReviewText(r.getReviewText());
        dto.setCreatedAt(r.getCreatedAt());
        return dto;
    }

    public Long getReviewId() { return reviewId; }
    public void setReviewId(Long reviewId) { this.reviewId = reviewId; }

    public PatientDTO getPatient() { return patient; }
    public void setPatient(PatientDTO patient) { this.patient = patient; }

    public DoctorDTO getDoctor() { return doctor; }
    public void setDoctor(DoctorDTO doctor) { this.doctor = doctor; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public String getReviewText() { return reviewText; }
    public void setReviewText(String reviewText) { this.reviewText = reviewText; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
