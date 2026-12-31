package com.example.demo.security;

import com.example.demo.controllers.SubjectController;
import com.example.demo.dto.response.SubjectResponseDTO;
import com.example.demo.entities.AuthSessionEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.UnauthorizedException;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.services.AuthService;
import com.example.demo.services.EmailService;
import com.example.demo.services.SubjectService;
import com.example.demo.services.VerificationCodeService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class JwtVersionSecurityTest {

    private JwtService jwtService;
    private UserRepository userRepository;
    private CustomUserDetailsService userDetailsService;
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", "testSecretKeyWithEnoughLengthForHmac256Algorithm");
        ReflectionTestUtils.setField(jwtService, "expiration", 3600000L);

        userRepository = mock(UserRepository.class);
        userDetailsService = new CustomUserDetailsService(userRepository);
        jwtAuthenticationFilter = new JwtAuthenticationFilter(jwtService, userDetailsService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void userEntity_ShouldIncrementVersionOnlyWhenPasswordChanges() {
        UserEntity user = new UserEntity();
        assertEquals(1, user.getVersion());

        user.setPassword("hash-inicial");
        assertEquals(1, user.getVersion());

        user.setName("Novo Nome");
        user.setActive(false);
        assertEquals(1, user.getVersion());

        user.setPassword("hash-editada");
        assertEquals(2, user.getVersion());

        user.setPassword("hash-editada");
        assertEquals(2, user.getVersion());

        user.setPassword("hash-terceira");
        assertEquals(3, user.getVersion());
    }

    @Test
    void jwtService_ShouldGenerateAndExtractUserIdAndTokenVersion() {
        UUID userId = UUID.randomUUID();
        String accessToken = jwtService.generateAccessToken(userId, 3);
        String refreshToken = jwtService.generateRefreshToken(userId, 3);

        assertEquals(userId, jwtService.extractUserId(accessToken));
        assertEquals(3, jwtService.extractVersion(accessToken));
        assertEquals(3, jwtService.extractVersion(refreshToken));
    }

    @Test
    void jwtFilter_ShouldAuthenticateWhenTokenVersionMatchesUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setName("Maria");
        user.setEmail("novo-email@example.com");
        user.setPassword("hash");
        user.setActive(true);
        user.setVersion(2);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        String token = jwtService.generateAccessToken(userId, 2);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("access_token", token));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertEquals("novo-email@example.com", authentication.getName());
        assertInstanceOf(CustomUserDetails.class, authentication.getPrincipal());
        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        assertEquals(userId, principal.getId());
        assertEquals("Maria", principal.getName());
        assertEquals(2, principal.getVersion());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void controller_ShouldGetUserIdFromCustomUserDetails() throws Exception {
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setName("Maria");
        user.setEmail("user@example.com");
        user.setPassword("hash");
        user.setActive(true);
        user.setVersion(1);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        SubjectService subjectService = mock(SubjectService.class);
        when(subjectService.list(userId)).thenReturn(List.of(
                SubjectResponseDTO.builder().id(UUID.randomUUID()).name("Matemática").build()
        ));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SubjectController(subjectService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .addFilters(jwtAuthenticationFilter)
                .build();

        String token = jwtService.generateAccessToken(userId, 1);

        mockMvc.perform(get("/api/subjects").cookie(new Cookie("access_token", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Matemática"));

        verify(subjectService).list(userId);
    }

    @Test
    void jwtFilter_ShouldNotAuthenticateWhenTokenVersionIsOutdated() throws Exception {
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setEmail("user@example.com");
        user.setPassword("hash-novo");
        user.setActive(true);
        user.setVersion(2);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        String oldToken = jwtService.generateAccessToken(userId, 1);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("access_token", oldToken));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void authServiceRefresh_ShouldRejectRefreshTokenWithOutdatedVersion() throws Exception {
        AuthSessionRepository sessionRepository = mock(AuthSessionRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        SubjectService subjectService = mock(SubjectService.class);
        AuthService authService = new AuthService(
                userRepository, sessionRepository, passwordEncoder, jwtService, subjectService,
                mock(StudyConfigRepository.class), mock(VerificationCodeService.class),
                mock(EmailService.class), mock(ClientIpResolver.class));

        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setEmail("user@example.com");
        user.setPassword("hash-novo");
        user.setVersion(2);

        String oldRefreshToken = jwtService.generateRefreshToken(userId, 1);
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        String hash = HexFormat.of().formatHex(digest.digest(oldRefreshToken.getBytes(StandardCharsets.UTF_8)));

        AuthSessionEntity session = new AuthSessionEntity();
        session.setUser(user);
        session.setRefreshTokenHash(hash);
        session.setExpiresAt(LocalDateTime.now().plusDays(1));
        session.setRevoked(false);

        when(sessionRepository.findByRefreshTokenHash(hash)).thenReturn(Optional.of(session));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh_token", oldRefreshToken));
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThrows(UnauthorizedException.class, () -> authService.refresh(request, response));
        verify(sessionRepository).deleteByUserId(user.getId());
    }
}
