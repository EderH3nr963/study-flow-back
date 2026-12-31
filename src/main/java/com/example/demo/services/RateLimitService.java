package com.example.demo.services;

import com.example.demo.exceptions.TooManyRequestsException;
import com.example.demo.security.ClientIpResolver;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class RateLimitService {

    private final ClientIpResolver clientIpResolver;
    private final Cache<String, Bucket> buckets;

    public RateLimitService(ClientIpResolver clientIpResolver) {
        this.clientIpResolver = clientIpResolver;
        this.buckets = Caffeine.newBuilder()
                .expireAfterAccess(1, TimeUnit.HOURS)
                .maximumSize(100_000)
                .build();
    }

    public void checkAuthRegister(HttpServletRequest request, String email) {
        String ip = clientIpResolver.resolveClientIp(request);
        consumeOrThrow("ip:register:" + ip, 5, Duration.ofMinutes(15));
        if (email != null && !email.isBlank()) {
            consumeOrThrow("email:register:" + normalizeEmail(email), 3, Duration.ofMinutes(15));
        }
    }

    public void checkAuthLogin(HttpServletRequest request, String email) {
        String ip = clientIpResolver.resolveClientIp(request);
        consumeOrThrow("ip:login:" + ip, 10, Duration.ofMinutes(5));
        if (email != null && !email.isBlank()) {
            consumeOrThrow("email:login:" + normalizeEmail(email), 5, Duration.ofMinutes(5));
        }
    }

    public void checkEmailChangeRequest(HttpServletRequest request, UUID userId) {
        String ip = clientIpResolver.resolveClientIp(request);
        consumeOrThrow("ip:email-change:" + ip, 5, Duration.ofMinutes(15));
        if (userId != null) {
            consumeOrThrow("user:email-change:" + userId, 3, Duration.ofMinutes(15));
        }
    }

    public void checkTwoFactorDisableRequest(HttpServletRequest request, UUID userId) {
        String ip = clientIpResolver.resolveClientIp(request);
        consumeOrThrow("ip:2fa-disable:" + ip, 5, Duration.ofMinutes(15));
        if (userId != null) {
            consumeOrThrow("user:2fa-disable:" + userId, 3, Duration.ofMinutes(15));
        }
    }

    public void checkForgotPassword(HttpServletRequest request, String email) {
        String ip = clientIpResolver.resolveClientIp(request);
        consumeOrThrow("ip:forgot-password:" + ip, 5, Duration.ofMinutes(15));
        if (email != null && !email.isBlank()) {
            consumeOrThrow("email:forgot-password:" + normalizeEmail(email), 3, Duration.ofMinutes(15));
        }
    }

    public void checkAuthTwoFactor(HttpServletRequest request, String email) {
        String ip = clientIpResolver.resolveClientIp(request);
        consumeOrThrow("ip:2fa:" + ip, 10, Duration.ofMinutes(5));
        if (email != null && !email.isBlank()) {
            consumeOrThrow("email:2fa:" + normalizeEmail(email), 5, Duration.ofMinutes(5));
        }
    }

    public void checkAuthRegisterVerify(HttpServletRequest request, String email) {
        String ip = clientIpResolver.resolveClientIp(request);
        consumeOrThrow("ip:register-verify:" + ip, 10, Duration.ofMinutes(15));
        if (email != null && !email.isBlank()) {
            consumeOrThrow("email:register-verify:" + normalizeEmail(email), 5, Duration.ofMinutes(15));
        }
    }

    public void checkResetPassword(HttpServletRequest request) {
        String ip = clientIpResolver.resolveClientIp(request);
        consumeOrThrow("ip:reset-password:" + ip, 10, Duration.ofMinutes(15));
    }

    private void consumeOrThrow(String key, int capacity, Duration window) {
        Bucket bucket = buckets.get(key, k -> createBucket(capacity, window));
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (!probe.isConsumed()) {
            long waitSeconds = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1L);
            throw new TooManyRequestsException(
                    "Muitas tentativas. Aguarde " + waitSeconds + " segundos antes de tentar novamente.",
                    waitSeconds);
        }
    }

    private Bucket createBucket(int capacity, Duration window) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(capacity)
                .refillIntervally(capacity, window)
                .build();
        return Bucket.builder()
                .addLimit(limit)
                .build();
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
