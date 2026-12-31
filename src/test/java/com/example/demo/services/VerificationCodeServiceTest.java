package com.example.demo.services;

import com.example.demo.services.VerificationCodeService.EmailChangeCodeData;
import com.example.demo.services.VerificationCodeService.RegistrationCodeData;
import com.example.demo.services.VerificationCodeService.TwoFactorCodeData;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VerificationCodeServiceTest {

    private final VerificationCodeService service = new VerificationCodeService();

    @Test
    void shouldGenerateSixDigitNumericCode() {
        String code = service.generateCode();
        assertNotNull(code);
        assertTrue(code.matches("^\\d{6}$"));
    }

    @Test
    void shouldStoreMatchAndInvalidateTwoFactorCode() {
        UUID userId = UUID.randomUUID();
        service.saveTwoFactorCode(userId, "123456");

        Optional<TwoFactorCodeData> stored = service.getTwoFactorCode(userId);
        assertTrue(stored.isPresent());
        assertNotEquals("123456", stored.get().codeHash());
        assertTrue(service.matches("123456", stored.get().codeHash()));
        assertFalse(service.matches("654321", stored.get().codeHash()));
        assertEquals(0, stored.get().attempts().get());

        stored.get().attempts().incrementAndGet();
        assertEquals(1, service.getTwoFactorCode(userId).orElseThrow().attempts().get());

        service.invalidateTwoFactorCode(userId);
        assertTrue(service.getTwoFactorCode(userId).isEmpty());
    }

    @Test
    void shouldStoreMatchAndInvalidateEmailChangeCode() {
        UUID userId = UUID.randomUUID();
        service.saveEmailChangeCode(userId, "new@example.com", "654321");

        Optional<EmailChangeCodeData> stored = service.getEmailChangeCode(userId);
        assertTrue(stored.isPresent());
        assertEquals("new@example.com", stored.get().newEmail());
        assertNotEquals("654321", stored.get().codeHash());
        assertTrue(service.matches("654321", stored.get().codeHash()));
        assertFalse(service.matches("123456", stored.get().codeHash()));
        assertEquals(0, stored.get().attempts().get());

        service.invalidateEmailChangeCode(userId);
        assertTrue(service.getEmailChangeCode(userId).isEmpty());
    }

    @Test
    void shouldOverwritePreviousCodeForSameUser() {
        UUID userId = UUID.randomUUID();
        service.saveTwoFactorCode(userId, "111111");
        service.saveTwoFactorCode(userId, "222222");

        TwoFactorCodeData stored = service.getTwoFactorCode(userId).orElseThrow();
        assertFalse(service.matches("111111", stored.codeHash()));
        assertTrue(service.matches("222222", stored.codeHash()));
    }

    @Test
    void shouldStoreMatchAndInvalidateRegistrationCodeCaseInsensitively() {
        service.saveRegistrationCode("User@Example.com", "Test User", "bcrypt-hash", "987654");

        Optional<RegistrationCodeData> stored = service.getRegistrationCode("user@example.com");
        assertTrue(stored.isPresent());
        assertEquals("Test User", stored.get().name());
        assertEquals("user@example.com", stored.get().email());
        assertEquals("bcrypt-hash", stored.get().passwordHash());
        assertTrue(service.matches("987654", stored.get().codeHash()));
        assertFalse(service.matches("123456", stored.get().codeHash()));

        service.invalidateRegistrationCode("USER@EXAMPLE.COM");
        assertTrue(service.getRegistrationCode("user@example.com").isEmpty());
    }

    @Test
    void shouldStoreAndInvalidateTwoFactorDisableCode() {
        UUID userId = UUID.randomUUID();
        service.saveTwoFactorDisableCode(userId, "444555");

        TwoFactorCodeData stored = service.getTwoFactorDisableCode(userId).orElseThrow();
        assertTrue(service.matches("444555", stored.codeHash()));
        assertFalse(service.matches(null, stored.codeHash()));

        service.invalidateTwoFactorDisableCode(userId);
        assertTrue(service.getTwoFactorDisableCode(userId).isEmpty());
    }

    @Test
    void shouldCreateRetrieveAndInvalidatePasswordResetToken() {
        UUID userId = UUID.randomUUID();
        String rawToken = service.createPasswordResetToken(userId, "Reset@Example.COM");

        assertNotNull(rawToken);
        var data = service.getPasswordResetToken("  " + rawToken + "  ").orElseThrow();
        assertEquals(userId, data.userId());
        assertEquals("reset@example.com", data.email());

        assertTrue(service.getPasswordResetToken("   ").isEmpty());
        assertTrue(service.getPasswordResetToken(null).isEmpty());

        service.invalidatePasswordResetToken(rawToken);
        assertTrue(service.getPasswordResetToken(rawToken).isEmpty());
    }
}
