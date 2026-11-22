package com.whosbigboy.tutandtam.repository;

import com.whosbigboy.tutandtam.entity.TourJournal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TourJournalRepository extends JpaRepository<TourJournal, String> {
    List<TourJournal> findByTourIdOrderByStartDateAsc(String tourId);

    Optional<TourJournal> findFirstByTourIdOrderByFinishDateDesc(String tourId);

    List<TourJournal> findByStartDateBetween(Instant from, Instant to);

    boolean existsByEventId(String eventId);

    boolean existsByTourIdAndEventId(String tourId, String eventId);

    @Query("select j from TourJournal j where (:tourId = '' or j.tourId = :tourId) "
            + "and (:status is null or j.status = :status)")
    Page<TourJournal> search(@Param("tourId") String tourId, @Param("status") Integer status, Pageable pageable);
}
