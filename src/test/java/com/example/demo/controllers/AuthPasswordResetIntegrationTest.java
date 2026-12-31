package com.example.demo.controllers;

import com.example.demo.dto.request.ForgotPasswordRequestDTO;
import com.example.demo.dto.request.ResetPasswordRequestDTO;
import com.example.demo.entities.AuthSessionEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.services.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class AuthPasswordResetIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthSessionRepository authSessionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmailService emailService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setName("Reset User");
        user.setEmail("reset-" + UUID.randomUUID() + "@test.com");
        user.setPassword(passwordEncoder.encode("OldPass123!"));
        user.setActive(true);
        user.setVersion(1);
        user = userRepository.saveAndFlush(user);
    }

    @Test
    @DisplayName("Fluxo completo: forgot-password envia link com #token= e reset-password redefine senha e invalida token")
    void forgotAndResetPasswordFlowShouldWorkAndInvalidateToken() throws Exception {
        AuthSessionEntity session = new AuthSessionEntity();
        session.setUser(user);
        session.setRefreshTokenHash("active-session-hash");
        session.setExpiresAt(LocalDateTime.now().plusDays(1));
        session.setRevoked(false);
        authSessionRepository.saveAndFlush(session);

        ForgotPasswordRequestDTO forgotRequest = new ForgotPasswordRequestDTO();
        forgotRequest.setEmail(user.getEmail());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotRequest)))
                .andExpect(status().isAccepted());

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetLink(eq(user.getEmail()), linkCaptor.capture());

        String link = linkCaptor.getValue();
        assertTrue(link.contains("/reset-password#token="), "Link deve conter /reset-password#token=");
        String rawToken = link.substring(link.indexOf("#token=") + "#token=".length());

        ResetPasswordRequestDTO resetRequest = new ResetPasswordRequestDTO();
        resetRequest.setToken(rawToken);
        resetRequest.setNewPassword("NewStrongPass123!");
        resetRequest.setConfirmPassword("NewStrongPass123!");

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetRequest)))
                .andExpect(status().isNoContent());

        UserEntity updated = userRepository.findById(user.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("NewStrongPass123!", updated.getPassword()));
        assertEquals(2, updated.getVersion());
        assertTrue(authSessionRepository.findActiveSessionsByUserId(user.getId(), LocalDateTime.now()).isEmpty());

        // Token deve ser de uso único
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetRequest)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("forgot-password deve retornar 202 sem enviar e-mail quando conta não existe")
    void forgotPasswordShouldReturnAcceptedForUnknownEmail() throws Exception {
        ForgotPasswordRequestDTO forgotRequest = new ForgotPasswordRequestDTO();
        forgotRequest.setEmail("nao-existe-" + UUID.randomUUID() + "@test.com");

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotRequest)))
                .andExpect(status().isAccepted());

        verify(emailService, never()).sendPasswordResetLink(anyString(), anyString());
    }

    @Test
    @DisplayName("reset-password deve rejeitar senhas divergentes")
    void resetPasswordShouldRejectMismatchedPasswords() throws Exception {
        ResetPasswordRequestDTO resetRequest = new ResetPasswordRequestDTO();
        resetRequest.setToken("any-token");
        resetRequest.setNewPassword("NewStrongPass123!");
        resetRequest.setConfirmPassword("DifferentPass123!");

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetRequest)))
                .andExpect(status().isBadRequest());
    }
}
