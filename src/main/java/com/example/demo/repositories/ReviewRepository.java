package com.example.demo.repositories;

import com.example.demo.entities.ReviewEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<ReviewEntity, UUID> {

    List<ReviewEntity> findByUserId(UUID userId);

    List<ReviewEntity> findByOriginalStudySessionId(UUID sessionId);

    @Query("SELECT r FROM ReviewEntity r " +
            "JOIN FETCH r.topic t " +
            "JOIN FETCH t.subject " +
            "WHERE r.user.id = :userId AND r.status = :status " +
            "ORDER BY r.scheduledDate ASC, r.reviewLevel ASC")
    List<ReviewEntity> findByUserIdAndStatusWithDetails(
            @Param("userId") UUID userId,
            @Param("status") ReviewEntity.ReviewStatus status);

    List<ReviewEntity> findByStudySessionId(UUID sessionId);

    @Query("SELECT r FROM ReviewEntity r " +
            "JOIN FETCH r.topic t " +
            "JOIN FETCH t.subject " +
            "LEFT JOIN FETCH r.studySession " +
            "WHERE r.user.id = :userId " +
            "AND r.status = :status " +
            "AND r.scheduledDate >= :start " +
            "AND r.scheduledDate <= :end " +
            "ORDER BY r.scheduledDate ASC")
    List<ReviewEntity> findByUserIdAndStatusAndScheduledDateBetween(
            @Param("userId") UUID userId,
            @Param("status") ReviewEntity.ReviewStatus status,
            @Param("start") java.time.LocalDate start,
            @Param("end") java.time.LocalDate end);
}
