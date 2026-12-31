package com.example.demo.repositories;

import com.example.demo.entities.StudySessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface StudySessionRepository extends JpaRepository<StudySessionEntity, UUID> {
    
    List<StudySessionEntity> findByUserId(UUID userId);
    List<StudySessionEntity> findByTopicId(UUID topicId);
    
    @Query("SELECT DISTINCT s FROM StudySessionEntity s " +
            "LEFT JOIN FETCH s.subject " +
            "LEFT JOIN FETCH s.topic " +
            "WHERE s.user.id = :userId " +
            "ORDER BY s.createdAt DESC")
    List<StudySessionEntity> findByUserIdWithDetails(@Param("userId") UUID userId);
    
    @Query("SELECT s.subject.id AS subjectId, MAX(s.createdAt) AS lastStudyDate " +
            "FROM StudySessionEntity s " +
            "WHERE s.user.id = :userId " +
            "AND s.sessionType = com.example.demo.entities.StudySessionEntity.SessionType.STUDY " +
            "AND s.createdAt <= :referenceDate " +
            "GROUP BY s.subject.id")
    List<StudySessionRepository.SubjectLastStudy> findLastStudyDates(
            @Param("userId") UUID userId,
            @Param("referenceDate") LocalDateTime referenceDate);
    
    @Query("SELECT COUNT(s) FROM StudySessionEntity s " +
            "WHERE s.user.id = :userId " +
            "AND s.sessionType = com.example.demo.entities.StudySessionEntity.SessionType.STUDY " +
            "AND s.createdAt >= :start " +
            "AND s.createdAt < :end")
    Long countByUserIdAndDateRange(
            @Param("userId") UUID userId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
    
    @Query("SELECT s FROM StudySessionEntity s " +
            "LEFT JOIN FETCH s.subject " +
            "LEFT JOIN FETCH s.topic " +
            "WHERE s.user.id = :userId " +
            "AND s.sessionType = com.example.demo.entities.StudySessionEntity.SessionType.STUDY " +
            "AND s.createdAt >= :start " +
            "AND s.createdAt < :end " +
            "ORDER BY s.createdAt ASC")
    List<StudySessionEntity> findAllSessionsInRangeWithoutTypeReview(
            @Param("userId") UUID userId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    interface SubjectLastStudy {
        UUID getSubjectId();
        LocalDateTime getLastStudyDate();
    }
}