package com.example.demo.services;

import com.example.demo.dto.request.LoginRequestDTO;
import com.example.demo.dto.response.AuthResponseDTO;
import com.example.demo.entities.AuthSessionEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.UnauthorizedException;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.security.ClientIpResolver;
import com.example.demo.security.JwtService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceSessionTest {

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

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setName("Maria");
        user.setEmail("maria@example.com");
        user.setPassword("hashed");
        user.setActive(true);
        user.setTwoFactorEnabled(false);
        user.setVersion(1);
    }

    @Test
    void login_WithoutTwoFactor_CreatesSessionAndSetsCookies() {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail("  MARIA@Example.COM ");
        request.setPassword("secret");

        MockHttpServletRequest httpRequest = new MockHttpServletRequest();
        httpRequest.addHeader("User-Agent", "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) Mobile");
        MockHttpServletResponse httpResponse = new MockHttpServletResponse();

        when(userRepository.findByEmail("maria@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);
        when(jwtService.generateAccessToken(user.getId(), 1)).thenReturn("access-1");
        when(jwtService.generateRefreshToken(user.getId(), 1)).thenReturn("refresh-1");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);
        when(clientIpResolver.resolveClientIp(httpRequest)).thenReturn("127.0.0.1");

        AuthResponseDTO result = authService.login(request, httpRequest, httpResponse);

        assertFalse(result.getTwoFactorRequired());
        assertEquals("Bearer", result.getTokenType());
        assertEquals(3600L, result.getExpiresIn());
        assertEquals("maria@example.com", result.getUserInfo().getEmail());

        ArgumentCaptor<AuthSessionEntity> sessionCaptor = ArgumentCaptor.forClass(AuthSessionEntity.class);
        verify(sessionRepository).save(sessionCaptor.capture());
        AuthSessionEntity saved = sessionCaptor.getValue();
        assertEquals("Mobile", saved.getDeviceType());
        assertEquals("Localhost", saved.getLocation());
        assertFalse(saved.getRevoked());

        List<String> setCookies = httpResponse.getHeaders(HttpHeaders.SET_COOKIE);
        assertEquals(2, setCookies.size());
        assertTrue(setCookies.stream().anyMatch(c -> c.contains("access_token=access-1")));
        assertTrue(setCookies.stream().anyMatch(c -> c.contains("refresh_token=refresh-1")));
    }

    @Test
    void login_WhenUserInactiveOrWrongPassword_ThrowsUnauthorized() {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail("maria@example.com");
        request.setPassword("wrong");

        when(userRepository.findByEmail("maria@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThrows(UnauthorizedException.class,
                () -> authService.login(request, new MockHttpServletRequest(), new MockHttpServletResponse()));

        user.setActive(false);
        assertThrows(UnauthorizedException.class,
                () -> authService.login(request, new MockHttpServletRequest(), new MockHttpServletResponse()));
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void refresh_WithValidSession_RotatesTokensAndRevokesOldSession() throws Exception {
        String oldRefresh = "old-refresh-token";
        String oldHash = sha256(oldRefresh);

        AuthSessionEntity oldSession = new AuthSessionEntity();
        oldSession.setUser(user);
        oldSession.setRefreshTokenHash(oldHash);
        oldSession.setExpiresAt(LocalDateTime.now().plusDays(1));
        oldSession.setRevoked(false);
        oldSession.setLoginAt(LocalDateTime.now().minusHours(3));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh_token", oldRefresh));
        request.addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0)");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.validateToken(oldRefresh)).thenReturn(true);
        when(jwtService.extractVersion(oldRefresh)).thenReturn(1);
        when(sessionRepository.findByRefreshTokenHash(oldHash)).thenReturn(Optional.of(oldSession));
        when(jwtService.generateAccessToken(user.getId(), 1)).thenReturn("new-access");
        when(jwtService.generateRefreshToken(user.getId(), 1)).thenReturn("new-refresh");
        when(clientIpResolver.resolveClientIp(request)).thenReturn("198.51.100.10");

        authService.refresh(request, response);

        assertTrue(oldSession.getRevoked());
        verify(sessionRepository, times(2)).save(any(AuthSessionEntity.class));
        List<String> setCookies = response.getHeaders(HttpHeaders.SET_COOKIE);
        assertTrue(setCookies.stream().anyMatch(c -> c.contains("access_token=new-access")));
        assertTrue(setCookies.stream().anyMatch(c -> c.contains("refresh_token=new-refresh")));
    }

    @Test
    void refresh_WhenSessionAlreadyRevoked_DeletesAllUserSessionsAndThrowsUnauthorized() throws Exception {
        String reusedRefresh = "reused-refresh-token";
        String hash = sha256(reusedRefresh);

        AuthSessionEntity revokedSession = new AuthSessionEntity();
        revokedSession.setUser(user);
        revokedSession.setRefreshTokenHash(hash);
        revokedSession.setExpiresAt(LocalDateTime.now().plusDays(1));
        revokedSession.setRevoked(true);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh_token", reusedRefresh));

        when(jwtService.validateToken(reusedRefresh)).thenReturn(true);
        when(jwtService.extractVersion(reusedRefresh)).thenReturn(1);
        when(sessionRepository.findByRefreshTokenHash(hash)).thenReturn(Optional.of(revokedSession));

        assertThrows(UnauthorizedException.class,
                () -> authService.refresh(request, new MockHttpServletResponse()));
        verify(sessionRepository).deleteByUserId(user.getId());
    }

    @Test
    void refresh_WhenCookieMissing_ThrowsUnauthorized() {
        assertThrows(UnauthorizedException.class,
                () -> authService.refresh(new MockHttpServletRequest(), new MockHttpServletResponse()));
    }

    @Test
    void logout_RevokesSessionAndClearsCookies() throws Exception {
        String refresh = "refresh-to-revoke";
        String hash = sha256(refresh);

        AuthSessionEntity session = new AuthSessionEntity();
        session.setUser(user);
        session.setRefreshTokenHash(hash);
        session.setRevoked(false);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh_token", refresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(sessionRepository.findByRefreshTokenHash(hash)).thenReturn(Optional.of(session));

        authService.logout(request, response);

        assertTrue(session.getRevoked());
        verify(sessionRepository).save(session);
        List<String> setCookies = response.getHeaders(HttpHeaders.SET_COOKIE);
        assertTrue(setCookies.stream().anyMatch(c -> c.contains("access_token=;") && c.contains("Max-Age=0")));
        assertTrue(setCookies.stream().anyMatch(c -> c.contains("refresh_token=;") && c.contains("Max-Age=0")));
    }

    @Test
    void logoutAll_DeletesSessionsIncrementsVersionAndClearsCookies() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        authService.logoutAll(user.getId(), response);

        assertEquals(2, user.getVersion());
        verify(sessionRepository).deleteByUserId(user.getId());
        verify(userRepository).save(user);
        List<String> setCookies = response.getHeaders(HttpHeaders.SET_COOKIE);
        assertEquals(2, setCookies.size());
    }

    private String sha256(String value) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}
