package com.whosbigboy.tutandtam.repository;

import com.whosbigboy.tutandtam.entity.EventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface EventRepository extends JpaRepository<EventEntity, String> {

    @Query("select e from EventEntity e where (:q = '' or lower(e.name) like lower(concat('%', :q, '%'))) "
            + "and (:from is null or e.datetime >= :from) and (:to is null or e.datetime <= :to)")
    Page<EventEntity> search(@Param("q") String q, @Param("from") Instant from, @Param("to") Instant to,
                             Pageable pageable);
}
