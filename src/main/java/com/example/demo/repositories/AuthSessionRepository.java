package com.example.demo.repositories;

import com.example.demo.entities.AuthSessionEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuthSessionRepository extends JpaRepository<AuthSessionEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM AuthSessionEntity s WHERE s.refreshTokenHash = :refreshTokenHash")
    Optional<AuthSessionEntity> findByRefreshTokenHash(@Param("refreshTokenHash") String refreshTokenHash);
    void deleteByUserId(UUID userId);

    @Query("SELECT s FROM AuthSessionEntity s WHERE s.user.id = :userId AND s.revoked = false AND s.expiresAt > :now ORDER BY COALESCE(s.loginAt, s.createdAt) DESC")
    List<AuthSessionEntity> findActiveSessionsByUserId(@Param("userId") UUID userId, @Param("now") LocalDateTime now);

    Optional<AuthSessionEntity> findByIdAndUserId(UUID id, UUID userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM AuthSessionEntity s WHERE s.revoked = true OR s.expiresAt < :now")
    int deleteRevokedOrExpiredSessions(@Param("now") LocalDateTime now);
}
