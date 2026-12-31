package com.example.demo.services;

import com.example.demo.dto.request.EditPasswordRequestDTO;
import com.example.demo.dto.request.TwoFactorDisableVerifyDTO;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.InternalServiceException;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.services.VerificationCodeService.TwoFactorCodeData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTwoFactorTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthSessionRepository authSessionRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private EmailService emailService;
    @Mock
    private VerificationCodeService verificationCodeService;

    @InjectMocks
    private UserService userService;

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setName("StudyFlow User");
        user.setPassword("hashedPassword");
        user.setActive(true);
        user.setTwoFactorEnabled(false);

        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("Deve ativar o 2FA quando estiver desativado")
    void shouldEnableTwoFactorWhenDisabled() {
        userService.enableTwoFactor(user.getId());

        assertTrue(user.getTwoFactorEnabled());
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Deve lançar exceção ao tentar ativar 2FA já ativo")
    void shouldThrowWhenEnablingAlreadyEnabledTwoFactor() {
        user.setTwoFactorEnabled(true);

        assertThrows(BusinessException.class, () -> userService.enableTwoFactor(user.getId()));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve remover todas as sessões do usuário ao atualizar a senha")
    void shouldDeleteAuthSessionsWhenUpdatingPassword() {
        EditPasswordRequestDTO request = new EditPasswordRequestDTO();
        request.setCurrentPassword("oldPassword");
        request.setNewPassword("newPassword123");

        when(passwordEncoder.matches("oldPassword", "hashedPassword")).thenReturn(true);
        when(passwordEncoder.encode("newPassword123")).thenReturn("newHashedPassword");

        userService.updatePassword(user.getId(), request);

        assertEquals(2, user.getVersion());
        verify(userRepository).save(user);
        verify(authSessionRepository).deleteByUserId(user.getId());
    }

    @Test
    @DisplayName("Deve gerar código de 6 dígitos e enviar por e-mail ao solicitar desativação do 2FA")
    void shouldGenerateAndSendCodeWhenRequestingDisableTwoFactor() {
        user.setTwoFactorEnabled(true);
        when(verificationCodeService.generateCode()).thenReturn("654321");

        userService.requestDisableTwoFactor(user.getId());

        verify(verificationCodeService).saveTwoFactorDisableCode(user.getId(), "654321");
        verify(emailService).sendDisableTwoFactorCode(user.getEmail(), "654321");
    }

    @Test
    @DisplayName("Deve invalidar código se o envio de e-mail falhar ao solicitar desativação do 2FA")
    void shouldInvalidateCodeWhenEmailFailsOnDisableRequest() {
        user.setTwoFactorEnabled(true);
        when(verificationCodeService.generateCode()).thenReturn("654321");
        doThrow(new InternalServiceException("Mail error", null)).when(emailService).sendDisableTwoFactorCode(user.getEmail(), "654321");

        assertThrows(InternalServiceException.class, () -> userService.requestDisableTwoFactor(user.getId()));
        verify(verificationCodeService).invalidateTwoFactorDisableCode(user.getId());
    }

    @Test
    @DisplayName("Deve desativar o 2FA com código válido")
    void shouldDisableTwoFactorWithValidCode() {
        user.setTwoFactorEnabled(true);
        TwoFactorCodeData codeData = new TwoFactorCodeData("hashedCode", new AtomicInteger(0), Instant.now().plusSeconds(300));
        when(verificationCodeService.getTwoFactorDisableCode(user.getId())).thenReturn(Optional.of(codeData));
        when(verificationCodeService.matches("654321", "hashedCode")).thenReturn(true);

        TwoFactorDisableVerifyDTO dto = new TwoFactorDisableVerifyDTO();
        dto.setCode("654321");

        userService.verifyDisableTwoFactor(user.getId(), dto);

        assertFalse(user.getTwoFactorEnabled());
        verify(verificationCodeService).invalidateTwoFactorDisableCode(user.getId());
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Deve incrementar tentativas e lançar exceção quando código de desativação for inválido")
    void shouldIncrementAttemptsWhenDisableCodeIsInvalid() {
        user.setTwoFactorEnabled(true);
        AtomicInteger attempts = new AtomicInteger(0);
        TwoFactorCodeData codeData = new TwoFactorCodeData("hashedCode", attempts, Instant.now().plusSeconds(300));
        when(verificationCodeService.getTwoFactorDisableCode(user.getId())).thenReturn(Optional.of(codeData));
        when(verificationCodeService.matches("000000", "hashedCode")).thenReturn(false);

        TwoFactorDisableVerifyDTO dto = new TwoFactorDisableVerifyDTO();
        dto.setCode("000000");

        assertThrows(BusinessException.class, () -> userService.verifyDisableTwoFactor(user.getId(), dto));
        assertEquals(1, attempts.get());
        assertTrue(user.getTwoFactorEnabled());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve invalidar código ao exceder o limite de tentativas na desativação do 2FA")
    void shouldInvalidateCodeWhenMaxAttemptsExceededOnDisable() {
        user.setTwoFactorEnabled(true);
        TwoFactorCodeData codeData = new TwoFactorCodeData(
                "hashedCode",
                new AtomicInteger(VerificationCodeService.MAX_ATTEMPTS),
                Instant.now().plusSeconds(300)
        );
        when(verificationCodeService.getTwoFactorDisableCode(user.getId())).thenReturn(Optional.of(codeData));

        TwoFactorDisableVerifyDTO dto = new TwoFactorDisableVerifyDTO();
        dto.setCode("654321");

        assertThrows(BusinessException.class, () -> userService.verifyDisableTwoFactor(user.getId(), dto));
        verify(verificationCodeService).invalidateTwoFactorDisableCode(user.getId());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar exceção ao solicitar ou verificar desativação de 2FA já desativado")
    void shouldThrowWhenDisablingAlreadyDisabledTwoFactor() {
        user.setTwoFactorEnabled(false);

        assertThrows(BusinessException.class, () -> userService.requestDisableTwoFactor(user.getId()));

        TwoFactorDisableVerifyDTO dto = new TwoFactorDisableVerifyDTO();
        dto.setCode("654321");
        assertThrows(BusinessException.class, () -> userService.verifyDisableTwoFactor(user.getId(), dto));
        verify(verificationCodeService, never()).saveTwoFactorDisableCode(any(), any());
    }
}
