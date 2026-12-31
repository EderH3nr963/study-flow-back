package com.example.demo.services;

import com.example.demo.dto.request.RegisterRequestDTO;
import com.example.demo.dto.request.VerifyRegistrationRequestDTO;
import com.example.demo.entities.StudyConfigEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ConflictException;
import com.example.demo.exceptions.InternalServiceException;
import com.example.demo.exceptions.UnauthorizedException;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.security.ClientIpResolver;
import com.example.demo.security.JwtService;
import com.example.demo.services.VerificationCodeService.RegistrationCodeData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.DayOfWeek;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceRegisterTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthSessionRepository sessionRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private SubjectService subjectService;

    @Mock
    private StudyConfigRepository configRepository;

    @Mock
    private VerificationCodeService verificationCodeService;

    @Mock
    private EmailService emailService;

    @Mock
    private ClientIpResolver clientIpResolver;

    @InjectMocks
    private AuthService authService;

    private RegisterRequestDTO validRequest;

    @BeforeEach
    void setUp() {
        validRequest = new RegisterRequestDTO();
        validRequest.setName("Test User");
        validRequest.setEmail("test@example.com");
        validRequest.setPassword("Abc12345!@#");
        validRequest.setConfirmPassword("Abc12345!@#");
    }

    @Test
    void register_ShouldSaveCodeInMemoryAndSendEmailWithoutPersistingUserYet() {
        when(userRepository.existsByEmail(validRequest.getEmail())).thenReturn(false);
        when(passwordEncoder.encode(validRequest.getPassword())).thenReturn("encoded-hash");
        when(verificationCodeService.generateCode()).thenReturn("123456");

        authService.register(validRequest);

        verify(verificationCodeService).saveRegistrationCode(
                "test@example.com", "Test User", "encoded-hash", "123456");
        verify(emailService).sendRegistrationCode("test@example.com", "123456");
        verify(userRepository, never()).save(any(UserEntity.class));
        verify(configRepository, never()).save(any(StudyConfigEntity.class));
    }

    @Test
    void register_ShouldInvalidateCodeWhenEmailSendingFails() {
        when(userRepository.existsByEmail(validRequest.getEmail())).thenReturn(false);
        when(passwordEncoder.encode(validRequest.getPassword())).thenReturn("encoded-hash");
        when(verificationCodeService.generateCode()).thenReturn("123456");
        doThrow(new InternalServiceException("Mail error", null))
                .when(emailService).sendRegistrationCode(anyString(), anyString());

        assertThrows(InternalServiceException.class, () -> authService.register(validRequest));
        verify(verificationCodeService).invalidateRegistrationCode("test@example.com");
    }

    @Test
    void verifyRegistration_ShouldPersistUserAndInitialStudyConfig() {
        RegistrationCodeData pending = new RegistrationCodeData(
                "code-hash",
                "Test User",
                "test@example.com",
                "encoded-hash",
                new AtomicInteger(0),
                Instant.now().plusSeconds(600)
        );
        VerifyRegistrationRequestDTO verifyRequest = new VerifyRegistrationRequestDTO();
        verifyRequest.setEmail("test@example.com");
        verifyRequest.setCode("123456");

        when(verificationCodeService.getRegistrationCode("test@example.com"))
                .thenReturn(Optional.of(pending));
        when(verificationCodeService.matches("123456", "code-hash")).thenReturn(true);
        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });

        authService.verifyRegistration(verifyRequest);

        verify(verificationCodeService).invalidateRegistrationCode("test@example.com");
        verify(userRepository, times(1)).save(any(UserEntity.class));

        ArgumentCaptor<StudyConfigEntity> configCaptor = ArgumentCaptor.forClass(StudyConfigEntity.class);
        verify(configRepository, times(1)).save(configCaptor.capture());

        StudyConfigEntity savedConfig = configCaptor.getValue();
        assertNotNull(savedConfig.getUser());
        assertEquals("test@example.com", savedConfig.getUser().getEmail());
        assertEquals("encoded-hash", savedConfig.getUser().getPassword());
        assertEquals(3, savedConfig.getSubjectsPerDay());
        assertEquals(3, savedConfig.getReviewsPerDay());
        assertEquals(Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY), savedConfig.getAvailableWeekDays());
    }

    @Test
    void verifyRegistration_ShouldIncrementAttemptsOnInvalidCode() {
        AtomicInteger attempts = new AtomicInteger(0);
        RegistrationCodeData pending = new RegistrationCodeData(
                "code-hash",
                "Test User",
                "test@example.com",
                "encoded-hash",
                attempts,
                Instant.now().plusSeconds(600)
        );
        VerifyRegistrationRequestDTO verifyRequest = new VerifyRegistrationRequestDTO();
        verifyRequest.setEmail("test@example.com");
        verifyRequest.setCode("000000");

        when(verificationCodeService.getRegistrationCode("test@example.com"))
                .thenReturn(Optional.of(pending));
        when(verificationCodeService.matches("000000", "code-hash")).thenReturn(false);

        assertThrows(UnauthorizedException.class, () -> authService.verifyRegistration(verifyRequest));
        assertEquals(1, attempts.get());
        verify(userRepository, never()).save(any(UserEntity.class));
        verify(verificationCodeService, never()).invalidateRegistrationCode("test@example.com");
    }

    @Test
    void verifyRegistration_ShouldInvalidateCodeWhenMaxAttemptsReached() {
        RegistrationCodeData pending = new RegistrationCodeData(
                "code-hash",
                "Test User",
                "test@example.com",
                "encoded-hash",
                new AtomicInteger(VerificationCodeService.MAX_ATTEMPTS),
                Instant.now().plusSeconds(600)
        );
        VerifyRegistrationRequestDTO verifyRequest = new VerifyRegistrationRequestDTO();
        verifyRequest.setEmail("test@example.com");
        verifyRequest.setCode("123456");

        when(verificationCodeService.getRegistrationCode("test@example.com"))
                .thenReturn(Optional.of(pending));

        assertThrows(UnauthorizedException.class, () -> authService.verifyRegistration(verifyRequest));
        verify(verificationCodeService).invalidateRegistrationCode("test@example.com");
        verify(userRepository, never()).save(any(UserEntity.class));
    }

    @Test
    void register_ShouldRejectWhenPasswordsDoNotMatch() {
        validRequest.setConfirmPassword("differentPass123!");
        assertThrows(BusinessException.class, () -> authService.register(validRequest));
        verify(userRepository, never()).save(any(UserEntity.class));
    }

    @Test
    void register_ShouldRejectDuplicateEmail() {
        when(userRepository.existsByEmail(validRequest.getEmail())).thenReturn(true);
        assertThrows(ConflictException.class, () -> authService.register(validRequest));
        verify(userRepository, never()).save(any(UserEntity.class));
    }
}
