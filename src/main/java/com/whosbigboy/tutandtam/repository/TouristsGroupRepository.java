package com.whosbigboy.tutandtam.repository;

import com.whosbigboy.tutandtam.entity.TouristsGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface TouristsGroupRepository extends JpaRepository<TouristsGroup, String> {
    List<TouristsGroup> findByTouristId(String touristId);

    List<TouristsGroup> findByGroupId(String groupId);

    Page<TouristsGroup> findByGroupId(String groupId, Pageable pageable);

    boolean existsByTouristId(String touristId);

    boolean existsByGroupId(String groupId);

    boolean existsByGroupIdAndTouristId(String groupId, String touristId);
}
