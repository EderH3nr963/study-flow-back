package com.example.demo.services;

import com.example.demo.exceptions.InternalServiceException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class VerificationCodeService {

    public static final Duration TWO_FACTOR_TTL = Duration.ofMinutes(5);
    public static final Duration EMAIL_CHANGE_TTL = Duration.ofMinutes(10);
    public static final Duration REGISTRATION_TTL = Duration.ofMinutes(10);
    public static final Duration PASSWORD_RESET_TTL = Duration.ofMinutes(15);
    public static final int MAX_ATTEMPTS = 5;
    private static final long MAX_CACHE_SIZE = 10_000L;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final Cache<UUID, TwoFactorCodeData> twoFactorCodes = Caffeine.newBuilder()
            .expireAfterWrite(TWO_FACTOR_TTL)
            .maximumSize(MAX_CACHE_SIZE)
            .build();

    private final Cache<UUID, TwoFactorCodeData> twoFactorDisableCodes = Caffeine.newBuilder()
            .expireAfterWrite(TWO_FACTOR_TTL)
            .maximumSize(MAX_CACHE_SIZE)
            .build();

    private final Cache<UUID, EmailChangeCodeData> emailChangeCodes = Caffeine.newBuilder()
            .expireAfterWrite(EMAIL_CHANGE_TTL)
            .maximumSize(MAX_CACHE_SIZE)
            .build();

    private final Cache<String, RegistrationCodeData> registrationCodes = Caffeine.newBuilder()
            .expireAfterWrite(REGISTRATION_TTL)
            .maximumSize(MAX_CACHE_SIZE)
            .build();

    private final Cache<String, PasswordResetTokenData> passwordResetTokens = Caffeine.newBuilder()
            .expireAfterWrite(PASSWORD_RESET_TTL)
            .maximumSize(MAX_CACHE_SIZE)
            .build();

    public record TwoFactorCodeData(
            String codeHash,
            AtomicInteger attempts,
            Instant expiresAt
    ) {
        public boolean isExpired() {
            return expiresAt.isBefore(Instant.now());
        }
    }

    public record EmailChangeCodeData(
            String codeHash,
            String newEmail,
            AtomicInteger attempts,
            Instant expiresAt
    ) {
        public boolean isExpired() {
            return expiresAt.isBefore(Instant.now());
        }
    }

    public record RegistrationCodeData(
            String codeHash,
            String name,
            String email,
            String passwordHash,
            AtomicInteger attempts,
            Instant expiresAt
    ) {
        public boolean isExpired() {
            return expiresAt.isBefore(Instant.now());
        }
    }

    public record PasswordResetTokenData(
            UUID userId,
            String email,
            Instant expiresAt
    ) {
        public boolean isExpired() {
            return expiresAt.isBefore(Instant.now());
        }
    }

    public String generateCode() {
        return String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }

    public void saveTwoFactorCode(UUID userId, String rawCode) {
        TwoFactorCodeData data = new TwoFactorCodeData(
                hash(rawCode),
                new AtomicInteger(0),
                Instant.now().plus(TWO_FACTOR_TTL)
        );
        twoFactorCodes.put(userId, data);
    }

    public Optional<TwoFactorCodeData> getTwoFactorCode(UUID userId) {
        TwoFactorCodeData data = twoFactorCodes.getIfPresent(userId);
        if (data == null || data.isExpired()) {
            twoFactorCodes.invalidate(userId);
            return Optional.empty();
        }
        return Optional.of(data);
    }

    public void invalidateTwoFactorCode(UUID userId) {
        twoFactorCodes.invalidate(userId);
    }

    public void saveTwoFactorDisableCode(UUID userId, String rawCode) {
        TwoFactorCodeData data = new TwoFactorCodeData(
                hash(rawCode),
                new AtomicInteger(0),
                Instant.now().plus(TWO_FACTOR_TTL)
        );
        twoFactorDisableCodes.put(userId, data);
    }

    public Optional<TwoFactorCodeData> getTwoFactorDisableCode(UUID userId) {
        TwoFactorCodeData data = twoFactorDisableCodes.getIfPresent(userId);
        if (data == null || data.isExpired()) {
            twoFactorDisableCodes.invalidate(userId);
            return Optional.empty();
        }
        return Optional.of(data);
    }

    public void invalidateTwoFactorDisableCode(UUID userId) {
        twoFactorDisableCodes.invalidate(userId);
    }

    public void saveEmailChangeCode(UUID userId, String newEmail, String rawCode) {
        EmailChangeCodeData data = new EmailChangeCodeData(
                hash(rawCode),
                newEmail,
                new AtomicInteger(0),
                Instant.now().plus(EMAIL_CHANGE_TTL)
        );
        emailChangeCodes.put(userId, data);
    }

    public Optional<EmailChangeCodeData> getEmailChangeCode(UUID userId) {
        EmailChangeCodeData data = emailChangeCodes.getIfPresent(userId);
        if (data == null || data.isExpired()) {
            emailChangeCodes.invalidate(userId);
            return Optional.empty();
        }
        return Optional.of(data);
    }

    public void invalidateEmailChangeCode(UUID userId) {
        emailChangeCodes.invalidate(userId);
    }

    public void saveRegistrationCode(String email, String name, String passwordHash, String rawCode) {
        String key = normalizeEmail(email);
        RegistrationCodeData data = new RegistrationCodeData(
                hash(rawCode),
                name,
                key,
                passwordHash,
                new AtomicInteger(0),
                Instant.now().plus(REGISTRATION_TTL)
        );
        registrationCodes.put(key, data);
    }

    public Optional<RegistrationCodeData> getRegistrationCode(String email) {
        String key = normalizeEmail(email);
        RegistrationCodeData data = registrationCodes.getIfPresent(key);
        if (data == null || data.isExpired()) {
            registrationCodes.invalidate(key);
            return Optional.empty();
        }
        return Optional.of(data);
    }

    public void invalidateRegistrationCode(String email) {
        registrationCodes.invalidate(normalizeEmail(email));
    }

    public String createPasswordResetToken(UUID userId, String email) {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String tokenHash = hash(rawToken);
        passwordResetTokens.put(tokenHash, new PasswordResetTokenData(
                userId,
                normalizeEmail(email),
                Instant.now().plus(PASSWORD_RESET_TTL)
        ));
        return rawToken;
    }

    public Optional<PasswordResetTokenData> getPasswordResetToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        String tokenHash = hash(rawToken.trim());
        PasswordResetTokenData data = passwordResetTokens.getIfPresent(tokenHash);
        if (data == null || data.isExpired()) {
            passwordResetTokens.invalidate(tokenHash);
            return Optional.empty();
        }
        return Optional.of(data);
    }

    public void invalidatePasswordResetToken(String rawToken) {
        if (rawToken != null && !rawToken.isBlank()) {
            passwordResetTokens.invalidate(hash(rawToken.trim()));
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    public boolean matches(String rawCode, String expectedHash) {
        if (rawCode == null || expectedHash == null) {
            return false;
        }
        byte[] actualBytes = hash(rawCode).getBytes(StandardCharsets.UTF_8);
        byte[] expectedBytes = expectedHash.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(actualBytes, expectedBytes);
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedHash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encodedHash);
        } catch (NoSuchAlgorithmException e) {
            throw new InternalServiceException("Erro ao gerar hash do código", e);
        }
    }
}
