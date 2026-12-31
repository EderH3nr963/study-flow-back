package com.example.demo.repositories;

import com.example.demo.entities.StudyConfigEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface StudyConfigRepository extends JpaRepository<StudyConfigEntity, UUID> {
    Optional<StudyConfigEntity> findByUserId(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM StudyConfigEntity c WHERE c.user.id = :userId")
    Optional<StudyConfigEntity> findByUserIdWithLock(@Param("userId") UUID userId);
}