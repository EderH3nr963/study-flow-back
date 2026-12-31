package com.example.demo.controllers;

import com.example.demo.dto.response.ExecutionSummaryDTO;
import com.example.demo.dto.response.MockExamCalendarDTO;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.GlobalExceptionHandler;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.MockExamService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MockExamControllerTest {

    private MockExamService mockExamService;
    private MockMvc mockMvc;
    private UUID userId;

    @BeforeEach
    void setUp() {
        mockExamService = mock(MockExamService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new MockExamController(mockExamService))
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
    void schedule_ValidRequest_ReturnsOk() throws Exception {
        UUID examId = UUID.randomUUID();
        MockExamCalendarDTO dto = MockExamCalendarDTO.builder()
                .id(examId)
                .examDate(LocalDate.of(2027, 4, 15))
                .status("PENDING")
                .board("FUVEST")
                .build();

        when(mockExamService.schedule(eq(userId), any())).thenReturn(dto);

        mockMvc.perform(post("/api/mock-exams")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Simulado 1\",\"examDate\":\"2027-04-15\",\"board\":\"FUVEST\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(examId.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.board").value("FUVEST"));
    }

    @Test
    void schedule_BlankTitleOrMissingDate_ReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/mock-exams")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.examDate").exists());

        verifyNoInteractions(mockExamService);
    }

    @Test
    void complete_ValidRequest_ReturnsCompletedExam() throws Exception {
        UUID examId = UUID.randomUUID();
        MockExamCalendarDTO dto = MockExamCalendarDTO.builder()
                .id(examId)
                .status("COMPLETED")
                .execution(ExecutionSummaryDTO.builder().totalQuestions(50).correctQuestions(40).build())
                .build();

        when(mockExamService.complete(eq(userId), eq(examId), any())).thenReturn(dto);

        mockMvc.perform(patch("/api/mock-exams/{id}/complete", examId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"totalQuestions\":50,\"correctQuestions\":40}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.execution.correctQuestions").value(40));
    }

    @Test
    void getById_WhenForbidden_Returns403() throws Exception {
        UUID examId = UUID.randomUUID();
        when(mockExamService.getById(userId, examId)).thenThrow(new ForbiddenException("Acesso negado"));

        mockMvc.perform(get("/api/mock-exams/{id}", examId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }
}
