package com.example.demo.services;

import com.example.demo.dto.request.EditEmailRequestDTO;
import com.example.demo.dto.request.EditNameRequestDTO;
import com.example.demo.dto.request.EditPasswordRequestDTO;
import com.example.demo.dto.request.EmailVerificationDTO;
import com.example.demo.dto.response.UserResponseDTO;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ConflictException;
import com.example.demo.exceptions.InternalServiceException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.services.VerificationCodeService.EmailChangeCodeData;
import org.junit.jupiter.api.BeforeEach;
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
class UserServiceProfileTest {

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

    private UUID userId;
    private UserEntity user;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        user = new UserEntity();
        user.setId(userId);
        user.setName("Nome Atual");
        user.setEmail("atual@example.com");
        user.setPassword("hashedPassword");
        user.setActive(true);
        user.setTwoFactorEnabled(false);
    }

    @Test
    void getCurrentUser_ReturnsMappedUserDTO() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        UserResponseDTO dto = userService.getCurrentUser(userId);

        assertEquals(userId, dto.getId());
        assertEquals("Nome Atual", dto.getName());
        assertEquals("atual@example.com", dto.getEmail());
        assertTrue(dto.getActive());
        assertFalse(dto.getTwoFactorEnabled());
    }

    @Test
    void getUserById_WhenMissing_ThrowsResourceNotFound() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> userService.getCurrentUser(userId));
    }

    @Test
    void updateName_PersistsNewName() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        EditNameRequestDTO request = new EditNameRequestDTO();
        request.setName("Novo Nome");

        userService.updateName(userId, request);

        assertEquals("Novo Nome", user.getName());
        verify(userRepository).save(user);
    }

    @Test
    void updatePassword_WhenCurrentPasswordWrong_ThrowsBusinessException() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("errada", "hashedPassword")).thenReturn(false);

        EditPasswordRequestDTO request = new EditPasswordRequestDTO();
        request.setCurrentPassword("errada");
        request.setNewPassword("NovaSenha@123");

        assertThrows(BusinessException.class, () -> userService.updatePassword(userId, request));
        verify(userRepository, never()).save(any());
        verify(authSessionRepository, never()).deleteByUserId(any());
    }

    @Test
    void requestEmailChange_SendsNormalizedEmailCode() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("senhaAtual", "hashedPassword")).thenReturn(true);
        when(userRepository.existsByEmail("novo@example.com")).thenReturn(false);
        when(verificationCodeService.generateCode()).thenReturn("123456");

        EditEmailRequestDTO request = new EditEmailRequestDTO();
        request.setCurrentPassword("senhaAtual");
        request.setNewEmail("  NOVO@Example.COM ");

        userService.requestEmailChange(userId, request);

        verify(verificationCodeService).saveEmailChangeCode(userId, "novo@example.com", "123456");
        verify(emailService).sendVerificationCode(userId, "novo@example.com", "123456");
    }

    @Test
    void requestEmailChange_WhenEmailFails_InvalidatesCodeAndThrowsInternalServiceException() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("senhaAtual", "hashedPassword")).thenReturn(true);
        when(userRepository.existsByEmail("novo@example.com")).thenReturn(false);
        when(verificationCodeService.generateCode()).thenReturn("123456");
        doThrow(new InternalServiceException("Mail error", null))
                .when(emailService).sendVerificationCode(userId, "novo@example.com", "123456");

        EditEmailRequestDTO request = new EditEmailRequestDTO();
        request.setCurrentPassword("senhaAtual");
        request.setNewEmail("novo@example.com");

        assertThrows(InternalServiceException.class, () -> userService.requestEmailChange(userId, request));
        verify(verificationCodeService).invalidateEmailChangeCode(userId);
    }

    @Test
    void verifyEmailCode_UpdatesEmailWhenCodeIsValid() {
        EmailChangeCodeData codeData = new EmailChangeCodeData(
                "code-hash", "novo@example.com", new AtomicInteger(0), Instant.now().plusSeconds(300));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(verificationCodeService.getEmailChangeCode(userId)).thenReturn(Optional.of(codeData));
        when(verificationCodeService.matches("123456", "code-hash")).thenReturn(true);
        when(userRepository.existsByEmail("novo@example.com")).thenReturn(false);

        EmailVerificationDTO dto = new EmailVerificationDTO();
        dto.setCode("123456");

        userService.verifyEmailCode(userId, dto);

        assertEquals("novo@example.com", user.getEmail());
        verify(verificationCodeService).invalidateEmailChangeCode(userId);
        verify(userRepository).save(user);
    }

    @Test
    void verifyEmailCode_WhenEmailTakenInBetween_ThrowsConflictException() {
        EmailChangeCodeData codeData = new EmailChangeCodeData(
                "code-hash", "novo@example.com", new AtomicInteger(0), Instant.now().plusSeconds(300));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(verificationCodeService.getEmailChangeCode(userId)).thenReturn(Optional.of(codeData));
        when(verificationCodeService.matches("123456", "code-hash")).thenReturn(true);
        when(userRepository.existsByEmail("novo@example.com")).thenReturn(true);

        EmailVerificationDTO dto = new EmailVerificationDTO();
        dto.setCode("123456");

        assertThrows(ConflictException.class, () -> userService.verifyEmailCode(userId, dto));
        verify(verificationCodeService).invalidateEmailChangeCode(userId);
        verify(userRepository, never()).save(any());
    }

    @Test
    void verifyEmailCode_WhenInvalidCode_IncrementsAttempts() {
        AtomicInteger attempts = new AtomicInteger(0);
        EmailChangeCodeData codeData = new EmailChangeCodeData(
                "code-hash", "novo@example.com", attempts, Instant.now().plusSeconds(300));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(verificationCodeService.getEmailChangeCode(userId)).thenReturn(Optional.of(codeData));
        when(verificationCodeService.matches("000000", "code-hash")).thenReturn(false);

        EmailVerificationDTO dto = new EmailVerificationDTO();
        dto.setCode("000000");

        assertThrows(BusinessException.class, () -> userService.verifyEmailCode(userId, dto));
        assertEquals(1, attempts.get());
        verify(userRepository, never()).save(any());
    }
}
