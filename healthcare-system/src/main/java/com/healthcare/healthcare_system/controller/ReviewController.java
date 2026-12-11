package com.healthcare.healthcare_system.controller;

import com.healthcare.healthcare_system.dto.ReviewDTO;
import com.healthcare.healthcare_system.service.ReviewService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Reviews", description = "Submit and view feedback for doctors")
@RestController
@RequestMapping("/review")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;

    @PostMapping("/add")
    public ReviewDTO addReview(@RequestParam Long patientId,
                               @RequestParam Long doctorId,
                               @RequestParam Integer rating,
                               @RequestParam(required = false) String reviewText) {
        return ReviewDTO.fromEntity(reviewService.addReview(patientId, doctorId, rating, reviewText));
    }

    @GetMapping("/doctor/{doctorId}")
    public List<ReviewDTO> getDoctorReviews(@PathVariable Long doctorId) {
        return reviewService.getReviewsForDoctor(doctorId).stream()
                .map(ReviewDTO::fromEntity)
                .toList();
    }

    @GetMapping("/patient/{patientId}")
    public List<ReviewDTO> getPatientReviews(@PathVariable Long patientId) {
        return reviewService.getReviewsByPatient(patientId).stream()
                .map(ReviewDTO::fromEntity)
                .toList();
    }
}
