package com.example.demo.controllers;

import com.example.demo.dto.request.LoginRequestDTO;
import com.example.demo.entities.AuthSessionEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.security.JwtService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class AuthSessionControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthSessionRepository authSessionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setName("Sessão Teste");
        user.setEmail("sessao-" + UUID.randomUUID() + "@test.com");
        user.setPassword(passwordEncoder.encode("StrongPass123!"));
        user.setActive(true);
        user.setVersion(1);
        user.setTwoFactorEnabled(false);
        user = userRepository.saveAndFlush(user);
    }

    @Test
    @DisplayName("Login deve salvar local, hora de login e tipo de dispositivo e GET /api/auth/sessions deve listar sessões ativas")
    void loginAndGetSessionsShouldPopulateAndReturnMetadata() throws Exception {
        LoginRequestDTO loginRequest = new LoginRequestDTO();
        loginRequest.setEmail(user.getEmail());
        loginRequest.setPassword("StrongPass123!");

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36")
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();

        Cookie accessCookie = loginResult.getResponse().getCookie("access_token");
        Cookie refreshCookie = loginResult.getResponse().getCookie("refresh_token");
        assertNotNull(accessCookie);
        assertNotNull(refreshCookie);

        List<AuthSessionEntity> savedSessions = authSessionRepository.findActiveSessionsByUserId(user.getId(), LocalDateTime.now());
        assertEquals(1, savedSessions.size());
        AuthSessionEntity saved = savedSessions.get(0);
        assertEquals("Desktop", saved.getDeviceType());
        assertEquals("Localhost", saved.getLocation());
        assertNotNull(saved.getLoginAt());

        mockMvc.perform(get("/api/auth/sessions")
                        .cookie(accessCookie, refreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(saved.getId().toString())))
                .andExpect(jsonPath("$[0].deviceType", is("Desktop")))
                .andExpect(jsonPath("$[0].location", is("Localhost")))
                .andExpect(jsonPath("$[0].loginAt", notNullValue()))
                .andExpect(jsonPath("$[0].current", is(true)));

        mockMvc.perform(get("/api/auth/sessions/{id}", saved.getId())
                        .cookie(accessCookie, refreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(saved.getId().toString())))
                .andExpect(jsonPath("$.deviceType", is("Desktop")))
                .andExpect(jsonPath("$.current", is(true)));
    }

    @Test
    @DisplayName("GET /api/auth/sessions deve exigir autenticação")
    void getSessionsShouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/auth/sessions"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/auth/sessions/{id} deve retornar 404 para sessão de outro usuário")
    void getSessionByIdShouldReturnNotFoundForOtherUser() throws Exception {
        UserEntity otherUser = new UserEntity();
        otherUser.setName("Outro");
        otherUser.setEmail("other-" + UUID.randomUUID() + "@test.com");
        otherUser.setPassword("hash");
        otherUser.setActive(true);
        otherUser.setVersion(1);
        otherUser = userRepository.saveAndFlush(otherUser);

        AuthSessionEntity otherSession = new AuthSessionEntity();
        otherSession.setUser(otherUser);
        otherSession.setRefreshTokenHash("other-hash");
        otherSession.setExpiresAt(LocalDateTime.now().plusDays(1));
        otherSession.setRevoked(false);
        otherSession.setDeviceType("Mobile");
        otherSession.setLocation("IP 200.1.2.3");
        otherSession.setLoginAt(LocalDateTime.now());
        otherSession = authSessionRepository.saveAndFlush(otherSession);

        String accessToken = jwtService.generateAccessToken(user.getId(), user.getVersion());

        mockMvc.perform(get("/api/auth/sessions/{id}", otherSession.getId())
                        .cookie(new Cookie("access_token", accessToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/auth/sessions/{id}", otherSession.getId())
                        .cookie(new Cookie("access_token", accessToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/auth/sessions/{id} deve revogar a sessão escolhida do usuário")
    void deleteSessionShouldRevokeUserSession() throws Exception {
        AuthSessionEntity targetSession = new AuthSessionEntity();
        targetSession.setUser(user);
        targetSession.setRefreshTokenHash("target-hash");
        targetSession.setExpiresAt(LocalDateTime.now().plusDays(1));
        targetSession.setRevoked(false);
        targetSession.setDeviceType("Mobile");
        targetSession.setLocation("Localhost");
        targetSession.setLoginAt(LocalDateTime.now().minusHours(2));
        targetSession = authSessionRepository.saveAndFlush(targetSession);

        String accessToken = jwtService.generateAccessToken(user.getId(), user.getVersion());

        mockMvc.perform(delete("/api/auth/sessions/{id}", targetSession.getId())
                        .cookie(new Cookie("access_token", accessToken)))
                .andExpect(status().isNoContent());

        AuthSessionEntity updated = authSessionRepository.findById(targetSession.getId()).orElseThrow();
        assertTrue(updated.getRevoked());

        mockMvc.perform(get("/api/auth/sessions")
                        .cookie(new Cookie("access_token", accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
