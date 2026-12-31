package com.example.demo.services;

import com.example.demo.entities.AuthSessionEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class AuthSessionCleanupIntegrationTest {

    @Autowired
    private AuthSessionCleanupService cleanupService;

    @Autowired
    private AuthSessionRepository authSessionRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void cleanupRevokedAndExpiredSessionsRemovesOnlyRevokedOrExpired() {
        UserEntity user = new UserEntity();
        user.setName("Usuário Sessão");
        user.setEmail("sessao-" + UUID.randomUUID() + "@test.com");
        user.setPassword("hash");
        user.setActive(true);
        user = userRepository.saveAndFlush(user);

        AuthSessionEntity activeSession = saveSession(user, "active-hash", false, LocalDateTime.now().plusDays(1));
        AuthSessionEntity revokedSession = saveSession(user, "revoked-hash", true, LocalDateTime.now().plusDays(1));
        AuthSessionEntity expiredSession = saveSession(user, "expired-hash", false, LocalDateTime.now().minusMinutes(1));

        cleanupService.cleanupRevokedAndExpiredSessions();

        assertTrue(authSessionRepository.findById(activeSession.getId()).isPresent());
        assertFalse(authSessionRepository.findById(revokedSession.getId()).isPresent());
        assertFalse(authSessionRepository.findById(expiredSession.getId()).isPresent());
    }

    private AuthSessionEntity saveSession(UserEntity user, String hash, boolean revoked, LocalDateTime expiresAt) {
        AuthSessionEntity session = new AuthSessionEntity();
        session.setUser(user);
        session.setRefreshTokenHash(hash);
        session.setRevoked(revoked);
        session.setExpiresAt(expiresAt);
        return authSessionRepository.saveAndFlush(session);
    }
}
