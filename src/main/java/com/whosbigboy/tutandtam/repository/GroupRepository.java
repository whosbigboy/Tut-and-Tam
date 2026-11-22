package com.whosbigboy.tutandtam.repository;

import com.whosbigboy.tutandtam.entity.GroupEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GroupRepository extends JpaRepository<GroupEntity, String> {
    Optional<GroupEntity> findByGuideId(String guideId);

    List<GroupEntity> findByGuideIdOrderByCreationDatetimeDesc(String guideId);

    List<GroupEntity> findByTourId(String tourId);

    @Query("select g from GroupEntity g where (:q = '' or lower(g.name) like lower(concat('%', :q, '%'))) "
            + "and (:tourId = '' or g.tourId = :tourId)")
    Page<GroupEntity> search(@Param("q") String q, @Param("tourId") String tourId, Pageable pageable);
}
