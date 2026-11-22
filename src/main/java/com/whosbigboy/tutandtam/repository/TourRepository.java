package com.whosbigboy.tutandtam.repository;

import com.whosbigboy.tutandtam.entity.Tour;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TourRepository extends JpaRepository<Tour, String> {
    List<Tour> findByActiveTrue();

    List<Tour> findByFinishDateBeforeAndFeedbackRequestedAtIsNull(java.time.Instant moment);

    @Query("select t from Tour t where (:q = '' or lower(t.name) like lower(concat('%', :q, '%')) "
            + "or lower(coalesce(t.direction, '')) like lower(concat('%', :q, '%'))) "
            + "and (:active is null or t.active = :active)")
    Page<Tour> search(@Param("q") String q, @Param("active") Boolean active, Pageable pageable);
}
