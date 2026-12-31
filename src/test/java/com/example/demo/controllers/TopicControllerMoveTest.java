package com.example.demo.controllers;

import com.example.demo.dto.response.MoveResultDTO;
import com.example.demo.dto.response.TopicResponseDTO;
import com.example.demo.exceptions.GlobalExceptionHandler;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.TopicService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TopicControllerMoveTest {

    private TopicService topicService;
    private MockMvc mockMvc;
    private UUID userId;

    @BeforeEach
    void setUp() {
        topicService = mock(TopicService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new TopicController(topicService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        userId = UUID.randomUUID();
        CustomUserDetails principal = new CustomUserDetails(
                userId, "Usuário", "user@test.com", "hash", 1, List.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void move_ReturnsUpdatedScopes() throws Exception {
        UUID topicId = UUID.randomUUID();

        TopicResponseDTO moved = TopicResponseDTO.builder()
                .id(topicId)
                .name("Tópico A")
                .order(1)
                .build();
        MoveResultDTO result = MoveResultDTO.builder()
                .moved(moved)
                .sourceScope(List.of(moved))
                .targetScope(List.of(moved))
                .build();

        when(topicService.move(eq(userId), eq(topicId), eq(2))).thenReturn(result);

        mockMvc.perform(patch("/api/topics/{topicId}/move", topicId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetPosition\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moved.id").value(topicId.toString()))
                .andExpect(jsonPath("$.moved.order").value(1))
                .andExpect(jsonPath("$.targetScope[0].name").value("Tópico A"));

        verify(topicService).move(userId, topicId, 2);
    }

    @Test
    void move_InvalidTargetPosition_ReturnsBadRequest() throws Exception {
        UUID topicId = UUID.randomUUID();

        mockMvc.perform(patch("/api/topics/{topicId}/move", topicId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetPosition\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.targetPosition").exists());
    }
}