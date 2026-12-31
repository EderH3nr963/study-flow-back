package com.example.demo.repositories;

import com.example.demo.entities.MockExamEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface MockExamRepository extends JpaRepository<MockExamEntity, UUID> {

    @Query("SELECT m FROM MockExamEntity m LEFT JOIN FETCH m.studySession WHERE m.user.id = :userId")
    List<MockExamEntity> findByUserId(@Param("userId") UUID userId);

    List<MockExamEntity> findByUserIdAndStatus(UUID userId, String status);

    @Query("SELECT m FROM MockExamEntity m LEFT JOIN FETCH m.studySession " +
            "WHERE m.user.id = :userId AND m.examDate >= :start AND m.examDate <= :end")
    List<MockExamEntity> findByUserIdAndExamDateBetween(
            @Param("userId") UUID userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    MockExamEntity findByStudySessionId(UUID studySessionId);

    List<MockExamEntity> findByUserIdAndExamDate(UUID userId, LocalDate examDate);
}