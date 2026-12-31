package com.example.demo.controllers;

import com.example.demo.dto.request.SubjectPriorityItemDTO;
import com.example.demo.dto.response.StudyConfigResponseDTO;
import com.example.demo.dto.response.SubjectSummaryDTO;
import com.example.demo.exceptions.GlobalExceptionHandler;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.StudyConfigService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudyConfigControllerTest {

    private StudyConfigService studyConfigService;
    private MockMvc mockMvc;
    private UUID userId;

    @BeforeEach
    void setUp() {
        studyConfigService = mock(StudyConfigService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new StudyConfigController(studyConfigService))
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
    void getConfig_ReturnsSubjectsWithIdNameAndPriority() throws Exception {
        UUID subjectId = UUID.randomUUID();
        StudyConfigResponseDTO response = StudyConfigResponseDTO.builder()
                .subjectsPerDay(2)
                .availableWeekDays(Set.of(DayOfWeek.MONDAY))
                .weeklyMockEnabled(false)
                .weeklySimulationDay(DayOfWeek.FRIDAY)
                .subjects(List.of(SubjectSummaryDTO.builder()
                        .id(subjectId)
                        .name("Matemática")
                        .priority(3)
                        .build()))
                .build();

        when(studyConfigService.getStudyConfig(userId)).thenReturn(response);

        mockMvc.perform(get("/api/study-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subjectsPerDay").value(2))
                .andExpect(jsonPath("$.subjects[0].id").value(subjectId.toString()))
                .andExpect(jsonPath("$.subjects[0].name").value("Matemática"))
                .andExpect(jsonPath("$.subjects[0].priority").value(3));
    }

    @Test
    void updateConfig_PassesSubjectPrioritiesToService() throws Exception {
        UUID subjectId = UUID.randomUUID();
        StudyConfigResponseDTO response = StudyConfigResponseDTO.builder()
                .subjectsPerDay(2)
                .availableWeekDays(Set.of(DayOfWeek.MONDAY))
                .weeklyMockEnabled(false)
                .weeklySimulationDay(DayOfWeek.FRIDAY)
                .subjects(List.of(SubjectSummaryDTO.builder()
                        .id(subjectId)
                        .name("Matemática")
                        .priority(3)
                        .build()))
                .build();

        when(studyConfigService.updateStudyConfig(eq(userId), eq(2), isNull(), eq(Set.of(DayOfWeek.MONDAY)),
                eq(false), eq(DayOfWeek.FRIDAY), argThat(priorities -> priorities != null
                        && priorities.size() == 1
                        && subjectId.equals(priorities.get(0).getId())
                        && Integer.valueOf(3).equals(priorities.get(0).getPriority()))))
                .thenReturn(response);

        String body = "{" +
                "\"subjectsPerDay\":2," +
                "\"availableWeekDays\":[\"MONDAY\"]," +
                "\"weeklyMockEnabled\":false," +
                "\"weeklySimulationDay\":\"FRIDAY\"," +
                "\"subjectPriorities\":[{\"id\":\"" + subjectId + "\",\"priority\":3}]" +
                "}";

        mockMvc.perform(put("/api/study-config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subjectsPerDay").value(2))
                .andExpect(jsonPath("$.weeklyMockEnabled").value(false))
                .andExpect(jsonPath("$.weeklySimulationDay").value("FRIDAY"))
                .andExpect(jsonPath("$.subjects[0].id").value(subjectId.toString()))
                .andExpect(jsonPath("$.subjects[0].priority").value(3));

        verify(studyConfigService).updateStudyConfig(
                eq(userId),
                eq(2),
                isNull(),
                eq(Set.of(DayOfWeek.MONDAY)),
                eq(false),
                eq(DayOfWeek.FRIDAY),
                argThat(priorities -> priorities != null
                        && priorities.size() == 1
                        && subjectId.equals(priorities.get(0).getId())
                        && Integer.valueOf(3).equals(priorities.get(0).getPriority())));
    }

    @Test
    void updateConfig_InvalidSubjectsPerDay_ReturnsBadRequest() throws Exception {
        mockMvc.perform(put("/api/study-config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectsPerDay\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.subjectsPerDay").exists());
    }
}
