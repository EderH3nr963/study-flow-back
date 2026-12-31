package com.example.demo.controllers;

import com.example.demo.dto.response.CalendarProjectionResponseDTO;
import com.example.demo.dto.response.StudySessionResponseDTO;
import com.example.demo.dto.response.SubjectResponseDTO;
import com.example.demo.exceptions.GlobalExceptionHandler;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.CalendarProjectionService;
import com.example.demo.services.StudySessionService;
import com.example.demo.services.SubjectService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DashboardControllerTest {

    private SubjectService subjectService;
    private StudySessionService studySessionService;
    private CalendarProjectionService calendarProjectionService;
    private MockMvc mockMvc;
    private UUID userId;

    @BeforeEach
    void setUp() {
        subjectService = mock(SubjectService.class);
        studySessionService = mock(StudySessionService.class);
        calendarProjectionService = mock(CalendarProjectionService.class);

        mockMvc = MockMvcBuilders.standaloneSetup(
                        new DashboardController(subjectService, studySessionService, calendarProjectionService))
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
    void getDashboardSummary_WithMonthAndYear_AggregatesAllServices() throws Exception {
        when(subjectService.list(userId)).thenReturn(List.of(
                SubjectResponseDTO.builder().id(UUID.randomUUID()).name("Biologia").build()));
        when(studySessionService.list(userId)).thenReturn(List.of(
                StudySessionResponseDTO.builder().id(UUID.randomUUID()).subjectName("Biologia").build()));
        when(calendarProjectionService.projectStudySchedule(userId, 5, 2027)).thenReturn(
                CalendarProjectionResponseDTO.builder()
                        .studyProjections(Collections.emptyList())
                        .reviews(Collections.emptyList())
                        .studySessions(Collections.emptyMap())
                        .mockExams(Collections.emptyList())
                        .completedMockExams(Collections.emptyList())
                        .build());

        mockMvc.perform(get("/api/dashboard")
                        .param("month", "5")
                        .param("year", "2027"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subjects[0].name").value("Biologia"))
                .andExpect(jsonPath("$.sessions[0].subjectName").value("Biologia"))
                .andExpect(jsonPath("$.calendarProjection.studyProjections").isEmpty());

        verify(calendarProjectionService).projectStudySchedule(userId, 5, 2027);
    }

    @Test
    void getDashboardSummary_WithoutParams_DefaultsToCurrentMonthAndYear() throws Exception {
        LocalDate now = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        when(subjectService.list(userId)).thenReturn(Collections.emptyList());
        when(studySessionService.list(userId)).thenReturn(Collections.emptyList());
        when(calendarProjectionService.projectStudySchedule(userId, now.getMonthValue(), now.getYear()))
                .thenReturn(CalendarProjectionResponseDTO.builder().build());

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk());

        verify(calendarProjectionService).projectStudySchedule(userId, now.getMonthValue(), now.getYear());
    }
}
