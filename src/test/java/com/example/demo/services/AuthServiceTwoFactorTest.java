package com.example.demo.services;

import com.example.demo.dto.request.LoginRequestDTO;
import com.example.demo.dto.request.TwoFactorRequestDTO;
import com.example.demo.dto.response.AuthResponseDTO;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.InternalServiceException;
import com.example.demo.exceptions.UnauthorizedException;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.security.ClientIpResolver;
import com.example.demo.security.JwtService;
import com.example.demo.services.VerificationCodeService.TwoFactorCodeData;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTwoFactorTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthSessionRepository sessionRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private VerificationCodeService verificationCodeService;
    @Mock
    private EmailService emailService;
    @Mock
    private StudyConfigRepository configRepository;
    @Mock
    private ClientIpResolver clientIpResolver;

    @InjectMocks
    private AuthService authService;

    private UserEntity user;
    private LoginRequestDTO loginRequest;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("test@example.com");
        user.setName("Test User");
        user.setPassword("hashedPassword");
        user.setActive(true);
        user.setTwoFactorEnabled(true);
        user.setVersion(1);

        loginRequest = new LoginRequestDTO();
        loginRequest.setEmail("test@example.com");
        loginRequest.setPassword("rawPassword");
    }

    @Test
    @DisplayName("Deve solicitar 2FA e salvar código em memória quando habilitado para o usuário")
    void shouldRequireTwoFactorWhenEnabled() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("rawPassword", "hashedPassword")).thenReturn(true);
        when(verificationCodeService.generateCode()).thenReturn("123456");

        AuthResponseDTO response = authService.login(loginRequest, mock(HttpServletRequest.class), mock(HttpServletResponse.class));

        assertTrue(response.getTwoFactorRequired());
        assertNull(response.getUserInfo());
        verify(verificationCodeService).saveTwoFactorCode(user.getId(), "123456");
        verify(emailService).sendTwoFactorCode(user.getEmail(), "123456");
    }

    @Test
    @DisplayName("Deve invalidar código em memória se envio de e-mail falhar")
    void shouldInvalidateCodeWhenEmailFails() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("rawPassword", "hashedPassword")).thenReturn(true);
        when(verificationCodeService.generateCode()).thenReturn("123456");
        doThrow(new InternalServiceException("Mail error", null)).when(emailService).sendTwoFactorCode(user.getEmail(), "123456");

        assertThrows(InternalServiceException.class,
                () -> authService.login(loginRequest, mock(HttpServletRequest.class), mock(HttpServletResponse.class)));
        verify(verificationCodeService).invalidateTwoFactorCode(user.getId());
    }

    @Test
    @DisplayName("Deve finalizar login após verificação correta do código 2FA")
    void shouldFinalizeLoginWithCorrectCode() {
        TwoFactorCodeData codeData = new TwoFactorCodeData(
                "hashedCode",
                new AtomicInteger(0),
                Instant.now().plusSeconds(300)
        );

        TwoFactorRequestDTO request = new TwoFactorRequestDTO();
        request.setEmail(user.getEmail());
        request.setCode("123456");

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(verificationCodeService.getTwoFactorCode(user.getId())).thenReturn(Optional.of(codeData));
        when(verificationCodeService.matches("123456", "hashedCode")).thenReturn(true);
        when(jwtService.generateAccessToken(user.getId(), user.getVersion())).thenReturn("access-token");
        when(jwtService.generateRefreshToken(user.getId(), user.getVersion())).thenReturn("refresh-token");

        AuthResponseDTO response = authService.verifyTwoFactor(request, mock(HttpServletRequest.class), mock(HttpServletResponse.class));

        assertFalse(response.getTwoFactorRequired());
        assertNotNull(response.getUserInfo());
        verify(verificationCodeService).invalidateTwoFactorCode(user.getId());
    }

    @Test
    @DisplayName("Deve incrementar tentativas quando código 2FA for inválido")
    void shouldIncrementAttemptsOnInvalidCode() {
        AtomicInteger attempts = new AtomicInteger(0);
        TwoFactorCodeData codeData = new TwoFactorCodeData(
                "hashedCode",
                attempts,
                Instant.now().plusSeconds(300)
        );

        TwoFactorRequestDTO request = new TwoFactorRequestDTO();
        request.setEmail(user.getEmail());
        request.setCode("000000");

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(verificationCodeService.getTwoFactorCode(user.getId())).thenReturn(Optional.of(codeData));
        when(verificationCodeService.matches("000000", "hashedCode")).thenReturn(false);

        assertThrows(UnauthorizedException.class,
                () -> authService.verifyTwoFactor(request, mock(HttpServletRequest.class), mock(HttpServletResponse.class)));
        assertEquals(1, attempts.get());
        verify(verificationCodeService, never()).invalidateTwoFactorCode(user.getId());
    }

    @Test
    @DisplayName("Deve invalidar código quando limite de tentativas for atingido")
    void shouldInvalidateCodeWhenMaxAttemptsReached() {
        TwoFactorCodeData codeData = new TwoFactorCodeData(
                "hashedCode",
                new AtomicInteger(VerificationCodeService.MAX_ATTEMPTS),
                Instant.now().plusSeconds(300)
        );

        TwoFactorRequestDTO request = new TwoFactorRequestDTO();
        request.setEmail(user.getEmail());
        request.setCode("123456");

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(verificationCodeService.getTwoFactorCode(user.getId())).thenReturn(Optional.of(codeData));

        assertThrows(UnauthorizedException.class,
                () -> authService.verifyTwoFactor(request, mock(HttpServletRequest.class), mock(HttpServletResponse.class)));
        verify(verificationCodeService).invalidateTwoFactorCode(user.getId());
    }
}
