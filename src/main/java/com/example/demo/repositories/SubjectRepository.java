package com.example.demo.repositories;

import com.example.demo.entities.SubjectEntity;
import com.example.demo.repositories.projection.SubjectNextTopicProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubjectRepository extends JpaRepository<SubjectEntity, UUID> {

    List<SubjectEntity> findByUserId(UUID userId);

    List<SubjectEntity> findByUserIdAndActiveTrue(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SubjectEntity s WHERE s.id = :id")
    Optional<SubjectEntity> findByIdForUpdate(UUID id);
    
    @Query(nativeQuery = true, value = """
    SELECT CAST(s.id AS VARCHAR),
               s.name,
               s.color,
               s.priority,
               CAST(t.id AS VARCHAR),
               t.name
        FROM subjects s
        LEFT JOIN topics t ON t.subject_id = s.id
        WHERE s.user_id = :userId
          AND s.active = true
          AND EXISTS (
              SELECT 1
              FROM topics t2
              WHERE t2.subject_id = s.id
                AND t2.studied = FALSE
          )
        ORDER BY s.id,
                 CASE WHEN t.studied = FALSE THEN 0 ELSE 1 END,
                 COALESCE(t.sort_order, 2147483647),
                 t.id
    """)
    List<SubjectNextTopicProjection> findSubjectsWithNextTopic(@Param("userId") UUID userId);
    
    @Query("""
    SELECT DISTINCT s
    FROM SubjectEntity s
    LEFT JOIN FETCH s.topics t
    WHERE s.user.id = :userId
    """)
    List<SubjectEntity> findByUserIdWithTopics(@Param("userId") UUID userId);
}