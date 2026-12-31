package com.example.demo.controllers;

import com.example.demo.dto.response.CalendarProjectionResponseDTO;
import com.example.demo.dto.response.SubjectRefDTO;
import com.example.demo.dto.response.MockExamCalendarDTO;
import com.example.demo.dto.response.StudyProjectionDTO;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.CalendarProjectionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CalendarProjectionControllerTest {

    private CalendarProjectionService projectionService;
    private MockMvc mockMvc;
    private UUID userId;

    @BeforeEach
    void setUp() {
        projectionService = mock(CalendarProjectionService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new CalendarProjectionController(projectionService))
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
    void getProjection_ReturnsEventsWithContractFields() throws Exception {
        UUID subjectId = UUID.randomUUID();
        LocalDate monday = LocalDate.of(2027, 1, 4);
        LocalDate friday = LocalDate.of(2027, 1, 8);

        StudyProjectionDTO study = StudyProjectionDTO.builder()
                .date(monday)
                .subject(SubjectRefDTO.builder()
                        .id(subjectId)
                        .name("Matéria A")
                        .build())
                .subjectColor("#FF5733")
                .priority(3)
                .order(0)
                .build();
        MockExamCalendarDTO mockExam = MockExamCalendarDTO.builder()
                .date(friday)
                .examDate(friday)
                .status("SCHEDULED")
                .build();

        CalendarProjectionResponseDTO response = CalendarProjectionResponseDTO.builder()
                .studyProjections(List.of(study))
                .reviews(Collections.emptyList())
                .studySessions(Collections.emptyMap())
                .mockExams(List.of(mockExam))
                .completedMockExams(Collections.emptyList())
                .build();

        when(projectionService.projectStudySchedule(eq(userId), eq(1), eq(2027))).thenReturn(response);

        mockMvc.perform(get("/api/calendar/projection")
                        .param("month", "1")
                        .param("year", "2027"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studyProjections[0].date").value("2027-01-04"))
                .andExpect(jsonPath("$.studyProjections[0].subject.id").value(subjectId.toString()))
                .andExpect(jsonPath("$.studyProjections[0].subject.name").value("Matéria A"))
                .andExpect(jsonPath("$.studyProjections[0].priority").value(3))
                .andExpect(jsonPath("$.studyProjections[0].order").value(0))
                .andExpect(jsonPath("$.studyProjections[0].subjectColor").value("#FF5733"))
                .andExpect(jsonPath("$.mockExams[0].date").value("2027-01-08"))
                .andExpect(jsonPath("$.mockExams[0].status").value("SCHEDULED"))
                .andExpect(jsonPath("$.reviews").isEmpty())
                .andExpect(jsonPath("$.completedMockExams").isEmpty());

        verify(projectionService).projectStudySchedule(userId, 1, 2027);
    }
}
