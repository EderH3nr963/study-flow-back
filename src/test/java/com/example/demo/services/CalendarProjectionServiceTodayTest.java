package com.example.demo.services;

import com.example.demo.dto.response.CalendarProjectionResponseDTO;
import com.example.demo.dto.response.StudyProjectionDTO;
import com.example.demo.entities.StudyConfigEntity;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.repositories.MockExamRepository;
import com.example.demo.repositories.ReviewRepository;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.projection.SubjectNextTopicProjection;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CalendarProjectionServiceTodayTest {

    private SubjectRepository subjectRepository;
    private StudyConfigRepository configRepository;
    private StudySessionService studySessionService;
    private ReviewRepository reviewRepository;
    private MockExamRepository mockExamRepository;

    private CalendarProjectionService service;
    private UUID userId;
    private LocalDate today;

    @BeforeEach
    void setUp() {
        subjectRepository = mock(SubjectRepository.class);
        configRepository = mock(StudyConfigRepository.class);
        studySessionService = mock(StudySessionService.class);
        reviewRepository = mock(ReviewRepository.class);
        mockExamRepository = mock(MockExamRepository.class);

        service = new CalendarProjectionService(
                subjectRepository, configRepository, studySessionService,
                reviewRepository, mockExamRepository);
        userId = UUID.randomUUID();
        today = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
    }

    @Test
    void invalidYearThrowsBusinessException() {
        assertThrows(BusinessException.class, () -> service.projectStudySchedule(userId, 1, -1));
        assertThrows(BusinessException.class, () -> service.projectStudySchedule(userId, 1, 999999999));
    }

    @Test
    void noSessionsTodayReturnsAllPendingProjections() {
        SubjectEntity subjectA = subject("Matéria A", 3);
        SubjectEntity subjectB = subject("Matéria B", 2);

        when(configRepository.findByUserId(userId)).thenReturn(java.util.Optional.of(config(subjectA, subjectB)));
        when(subjectRepository.findSubjectsWithNextTopic(userId)).thenReturn(subjectRows(subjectA, subjectB));
        when(studySessionService.loadSessionsByDateRaw(any(), any(), any()))
                .thenReturn(Collections.emptyMap());
        when(reviewRepository.findByUserIdAndStatusAndScheduledDateBetween(eq(userId), any(), any(), any()))
                .thenReturn(List.of());
        when(mockExamRepository.findByUserIdAndExamDateBetween(eq(userId), any(), any()))
                .thenReturn(List.of());

        CalendarProjectionResponseDTO response =
                service.projectStudySchedule(userId, today.getMonthValue(), today.getYear());

        // Filter projections to today only (other days in the month may also have projections)
        List<StudyProjectionDTO> todayProjections = response.getStudyProjections().stream()
                .filter(p -> p.getDate().equals(today))
                .collect(Collectors.toList());

        assertEquals(2, todayProjections.size(),
                "deve haver 2 projeções de estudo para hoje sem sessões realizadas");
        assertTrue(todayProjections.stream().allMatch(p -> p.getDate().equals(today)),
                "todas as projeções devem ser para hoje");
        assertTrue(response.getStudySessions().isEmpty(),
                "não deve haver sessões de estudo realizadas");
        assertTrue(response.getReviews().isEmpty(),
                "não deve haver revisões");
        assertTrue(response.getMockExams().isEmpty(),
                "não deve haver simulados");
        assertTrue(response.getCompletedMockExams().isEmpty(),
                "não devem haver simulados concluídos");
    }

    @Test
    void oneSessionTodayReturnsExecutionAndOnePendingProjection() {
        SubjectEntity subjectA = subject("Matéria A", 3);
        SubjectEntity subjectB = subject("Matéria B", 2);
        StudySessionEntity session = session(subjectA, today, 10, 45);

        when(configRepository.findByUserId(userId)).thenReturn(java.util.Optional.of(config(subjectA, subjectB)));
        when(subjectRepository.findSubjectsWithNextTopic(userId)).thenReturn(subjectRows(subjectA, subjectB));
        when(studySessionService.loadSessionsByDateRaw(any(), any(), any()))
                .thenReturn(Map.of(today, List.of(session)));
        when(reviewRepository.findByUserIdAndStatusAndScheduledDateBetween(eq(userId), any(), any(), any()))
                .thenReturn(List.of());
        when(mockExamRepository.findByUserIdAndExamDateBetween(eq(userId), any(), any()))
                .thenReturn(List.of());

        CalendarProjectionResponseDTO response =
                service.projectStudySchedule(userId, today.getMonthValue(), today.getYear());

        assertEquals(1, response.getStudySessions().get(today).size(),
                "a sessão realizada deve aparecer como execução");
        List<StudyProjectionDTO> todayProjections = response.getStudyProjections().stream()
                .filter(p -> p.getDate().equals(today))
                .collect(Collectors.toList());
        assertEquals(1, todayProjections.size(),
                "deve sobrar 1 projeção pendente para a matéria não estudada");
        assertTrue(todayProjections.stream().allMatch(p -> p.getDate().equals(today)),
                "a projeção pendente deve ser para hoje");
    }

    @Test
    void twoSessionsTodayLeaveNoPendingProjection() {
        SubjectEntity subjectA = subject("Matéria A", 3);
        SubjectEntity subjectB = subject("Matéria B", 2);

        when(configRepository.findByUserId(userId)).thenReturn(java.util.Optional.of(config(subjectA, subjectB)));
        when(subjectRepository.findSubjectsWithNextTopic(userId)).thenReturn(subjectRows(subjectA, subjectB));
        when(studySessionService.loadSessionsByDateRaw(any(), any(), any()))
                .thenReturn(Map.of(today, List.of(
                        session(subjectA, today, 10, 45),
                        session(subjectB, today, 8, 30))));
        when(reviewRepository.findByUserIdAndStatusAndScheduledDateBetween(eq(userId), any(), any(), any()))
                .thenReturn(List.of());
        when(mockExamRepository.findByUserIdAndExamDateBetween(eq(userId), any(), any()))
                .thenReturn(List.of());

        CalendarProjectionResponseDTO response =
                service.projectStudySchedule(userId, today.getMonthValue(), today.getYear());

        assertEquals(2, response.getStudySessions().get(today).size(),
                "as duas sessões realizadas devem aparecer como execução");
        List<StudyProjectionDTO> todayProjections = response.getStudyProjections().stream()
                .filter(p -> p.getDate().equals(today))
                .collect(Collectors.toList());
        assertEquals(0, todayProjections.size(),
                "não deve haver projeções pendentes quando ambas as matérias foram estudadas");
    }

    @Test
    void sessionsAboveDailyLimitAreStillReportedAsExecutions() {
        SubjectEntity subjectA = subject("Matéria A", 3);
        SubjectEntity subjectB = subject("Matéria B", 2);
        SubjectEntity subjectC = subject("Matéria C", 1);

        when(configRepository.findByUserId(userId)).thenReturn(java.util.Optional.of(config(subjectA, subjectB, subjectC)));
        when(subjectRepository.findSubjectsWithNextTopic(userId)).thenReturn(subjectRows(subjectA, subjectB, subjectC));
        when(studySessionService.loadSessionsByDateRaw(any(), any(), any()))
                .thenReturn(Map.of(today, List.of(
                        session(subjectA, today, 10, 45),
                        session(subjectB, today, 8, 30),
                        session(subjectC, today, 5, 20))));
        when(reviewRepository.findByUserIdAndStatusAndScheduledDateBetween(eq(userId), any(), any(), any()))
                .thenReturn(List.of());
        when(mockExamRepository.findByUserIdAndExamDateBetween(eq(userId), any(), any()))
                .thenReturn(List.of());

        CalendarProjectionResponseDTO response =
                service.projectStudySchedule(userId, today.getMonthValue(), today.getYear());

        assertEquals(3, response.getStudySessions().get(today).size(),
                "todas as sessões reais devem ser reportadas, mesmo acima do limite diário");
        List<StudyProjectionDTO> todayProjections = response.getStudyProjections().stream()
                .filter(p -> p.getDate().equals(today))
                .collect(Collectors.toList());
        assertEquals(0, todayProjections.size(),
                "não deve haver projeções pendentes quando todas as matérias foram estudadas");
    }

    @Test
    void sessionOnPastDayOfMonthAppearsInStudySessions() {
        Assumptions.assumeTrue(today.getDayOfMonth() > 1,
                "necessário um dia anterior dentro do mês corrente");
        SubjectEntity subjectA = subject("Matéria A", 3);
        SubjectEntity subjectB = subject("Matéria B", 2);
        LocalDate pastDay = today.minusDays(1);

        when(configRepository.findByUserId(userId)).thenReturn(java.util.Optional.of(config(subjectA, subjectB)));
        when(subjectRepository.findSubjectsWithNextTopic(userId)).thenReturn(subjectRows(subjectA, subjectB));
        when(studySessionService.loadSessionsByDateRaw(any(), any(), any()))
                .thenReturn(Map.of(pastDay, List.of(session(subjectA, pastDay, 10, 60))));
        when(reviewRepository.findByUserIdAndStatusAndScheduledDateBetween(eq(userId), any(), any(), any()))
                .thenReturn(List.of());
        when(mockExamRepository.findByUserIdAndExamDateBetween(eq(userId), any(), any()))
                .thenReturn(List.of());

        CalendarProjectionResponseDTO response =
                service.projectStudySchedule(userId, today.getMonthValue(), today.getYear());

        assertTrue(response.getStudySessions().containsKey(pastDay),
                "o dia passado com sessão deve aparecer no mapa de execuções");
        assertEquals(1, response.getStudySessions().get(pastDay).size(),
                "deve haver 1 sessão realizada no dia passado");
        List<StudyProjectionDTO> todayProjections = response.getStudyProjections().stream()
                .filter(p -> p.getDate().equals(today))
                .collect(Collectors.toList());
        assertEquals(2, todayProjections.size(),
                "projeções pendentes devem existir para hoje (ambas matérias)");
    }

    private StudyConfigEntity config(SubjectEntity... subjects) {
        StudyConfigEntity config = new StudyConfigEntity();
        config.setSubjectsPerDay(subjects.length);
        config.setAvailableWeekDays(new HashSet<>(Set.of(today.getDayOfWeek())));
        config.setWeeklyMockEnabled(false);
        return config;
    }

    private SubjectEntity subject(String name, int priority) {
        SubjectEntity subject = new SubjectEntity();
        subject.setId(UUID.randomUUID());
        subject.setName(name);
        subject.setPriority(priority);
        subject.setColor("#3366FF");
        subject.setActive(true);
        return subject;
    }

    private List<SubjectNextTopicProjection> subjectRows(SubjectEntity... subjects) {
        List<SubjectNextTopicProjection> rows = new ArrayList<>();
        for (SubjectEntity subject : subjects) {
            rows.add(new SubjectNextTopicProjection(
                    subject.getId().toString(),
                    subject.getName(),
                    subject.getColor(),
                    subject.getPriority(),
                    null,
                    null));
        }
        return rows;
    }

    private StudySessionEntity session(SubjectEntity subject, LocalDate day, int totalQuestions, int duration) {
        StudySessionEntity session = new StudySessionEntity();
        session.setId(UUID.randomUUID());
        session.setSubject(subject);
        session.setCreatedAt(day.atStartOfDay());
        session.setTotalQuestions(totalQuestions);
        session.setActualDuration(duration);
        return session;
    }
}
