package com.example.demo.services;

import com.example.demo.repositories.AuthSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthSessionCleanupService {

    private static final long CLEANUP_INTERVAL_MS = 30L * 60L * 1000L;

    private final AuthSessionRepository authSessionRepository;

    @Scheduled(fixedRate = CLEANUP_INTERVAL_MS)
    @Transactional
    public void cleanupRevokedAndExpiredSessions() {
        int deleted = authSessionRepository.deleteRevokedOrExpiredSessions(LocalDateTime.now());
        if (deleted > 0) {
            log.info("Limpeza de sessões concluída: {} sessões removidas.", deleted);
        }
    }
}
