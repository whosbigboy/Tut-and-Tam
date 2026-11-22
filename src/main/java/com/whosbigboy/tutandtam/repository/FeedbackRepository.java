package com.whosbigboy.tutandtam.repository;

import com.whosbigboy.tutandtam.entity.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface FeedbackRepository extends JpaRepository<Feedback, String> {
    List<Feedback> findByTourIdAndSubmittedAtBetween(String tourId, Instant from, Instant to);

    List<Feedback> findByTourIdAndTouristIdOrderBySubmittedAtDesc(String tourId, String touristId);

    List<Feedback> findByTourIdOrderBySubmittedAtDesc(String tourId);

    List<Feedback> findTop10ByOrderBySubmittedAtDesc();

    boolean existsByTouristIdAndTourId(String touristId, String tourId);
}
