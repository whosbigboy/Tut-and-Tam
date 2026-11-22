package com.whosbigboy.tutandtam.repository;

import com.whosbigboy.tutandtam.entity.SupportTicket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, String> {
    Page<SupportTicket> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    Page<SupportTicket> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(String status);

    List<SupportTicket> findByTouristIdOrderByCreatedAtDesc(String touristId);
}
