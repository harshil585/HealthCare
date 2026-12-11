package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.entity.Appointment;
import com.healthcare.healthcare_system.entity.Doctor;
import com.healthcare.healthcare_system.entity.Patient;
import com.healthcare.healthcare_system.entity.Review;
import com.healthcare.healthcare_system.exception.ResourceNotFoundException;
import com.healthcare.healthcare_system.repository.AppointmentRepository;
import com.healthcare.healthcare_system.repository.DoctorRepository;
import com.healthcare.healthcare_system.repository.PatientRepository;
import com.healthcare.healthcare_system.repository.ReviewRepository;
import com.healthcare.healthcare_system.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ReviewService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Transactional
    public Review addReview(Long patientId, Long doctorId, Integer rating, String reviewText) {
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        String ownerEmail = patient.getUser() != null ? patient.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You can only submit reviews for your own account.");

        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        if (rating == null || rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5");
        }

        if (!SecurityUtils.isAdmin() && SecurityUtils.getAuth() != null) {
            boolean hasCompletedAppointment = appointmentRepository.findByPatient_Id(patientId).stream()
                    .anyMatch(a -> a.getDoctor() != null
                            && doctorId.equals(a.getDoctor().getDoctorId())
                            && a.getStatus() == Appointment.Status.COMPLETED);
            if (!hasCompletedAppointment) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can only review a doctor after completing an appointment.");
            }
        }

        Review review = new Review();
        review.setPatient(patient);
        review.setDoctor(doctor);
        review.setRating(rating);
        review.setReviewText(reviewText);

        Review saved = reviewRepository.save(review);

        // Recalculate doctor's average rating and review count
        List<Review> docReviews = reviewRepository.findByDoctor_DoctorId(doctorId);
        if (!docReviews.isEmpty()) {
            double total = docReviews.stream().mapToInt(Review::getRating).sum();
            doctor.setAverageRating(Math.round((total / docReviews.size()) * 10.0) / 10.0);
            doctor.setReviewCount(docReviews.size());
            doctorRepository.save(doctor);
        }

        return saved;
    }

    public List<Review> getReviewsForDoctor(Long doctorId) {
        return reviewRepository.findByDoctor_DoctorIdOrderByCreatedAtDesc(doctorId);
    }

    public List<Review> getReviewsByPatient(Long patientId) {
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        String ownerEmail = patient.getUser() != null ? patient.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You cannot view another patient's reviews.");
        return reviewRepository.findByPatient_IdOrderByCreatedAtDesc(patientId);
    }
}
