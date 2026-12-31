package com.example.demo.services;

import com.example.demo.dto.response.CalendarProjectionResponseDTO;
import com.example.demo.dto.response.SubjectRefDTO;
import com.example.demo.dto.response.MockExamCalendarDTO;
import com.example.demo.dto.response.ReviewCalendarDTO;
import com.example.demo.dto.response.StudyProjectionDTO;
import com.example.demo.dto.response.StudySessionResponseDTO;
import com.example.demo.dto.response.TopicRefDTO;
import com.example.demo.dto.response.ProjectionEventDTO;
import com.example.demo.entities.ReviewEntity;
import com.example.demo.entities.StudyConfigEntity;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.repositories.MockExamRepository;
import com.example.demo.repositories.ReviewRepository;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.StudySessionRepository;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.TopicRepository;
import com.example.demo.repositories.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class CalendarProjectionServiceIntegrationTest {

    @Autowired
    private CalendarProjectionService projectionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private StudyConfigRepository configRepository;

    @Autowired
    private StudySessionRepository studySessionRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private MockExamRepository mockExamRepository;

    @Autowired
    private EntityManager entityManager;

    private UserEntity user;
    private LocalDate targetMonth;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setName("Usuário Projeção");
        user.setEmail("proj-" + UUID.randomUUID() + "@test.com");
        user.setPassword("hash");
        user.setActive(true);
        user = userRepository.saveAndFlush(user);
        targetMonth = LocalDate.now().plusMonths(1);
    }

    private StudyConfigEntity saveConfig(int subjectsPerDay,
                                         Set<DayOfWeek> availableWeekDays,
                                         boolean weeklyMockEnabled,
                                         DayOfWeek weeklySimulationDay) {
        StudyConfigEntity config = new StudyConfigEntity();
        config.setUser(user);
        config.setSubjectsPerDay(subjectsPerDay);
        config.setAvailableWeekDays(new HashSet<>(availableWeekDays));
        config.setWeeklyMockEnabled(weeklyMockEnabled);
        config.setWeeklySimulationDay(weeklySimulationDay);
        return configRepository.saveAndFlush(config);
    }

    private SubjectEntity createSubject(String name, int priority) {
        SubjectEntity subject = new SubjectEntity();
        subject.setUser(user);
        subject.setName(name);
        subject.setPriority(priority);
        subject.setActive(true);
        subject = subjectRepository.save(subject);

        // A projeção carrega apenas matérias com tópicos (findByUserIdAndActiveTrueWithTopics)
        TopicEntity topic = new TopicEntity();
        topic.setSubject(subject);
        topic.setName(name);
        topic.setOrder(1);
        topic.setActive(true);
        topicRepository.save(topic);

        return subject;
    }

    private void createStudySession(SubjectEntity subject, LocalDate studyDate) {
        StudySessionEntity session = new StudySessionEntity();
        session.setUser(user);
        session.setSubject(subject);
        studySessionRepository.saveAndFlush(session);
        entityManager.createNativeQuery("UPDATE study_sessions SET created_at = ? WHERE id = ?")
                .setParameter(1, java.sql.Timestamp.valueOf(studyDate.atStartOfDay()))
                .setParameter(2, session.getId())
                .executeUpdate();
    }

    private Map<String, Long> countBySubject(Map<LocalDate, List<ProjectionEventDTO>> projection) {
        return projection.values().stream()
                .flatMap(List::stream)
                .filter(event -> event.getType() == ProjectionEventDTO.Type.STUDY && event.getSubject() != null)
                .collect(Collectors.groupingBy(event -> event.getSubject().getName(), Collectors.counting()));
    }

    private Map<LocalDate, List<ProjectionEventDTO>> project() {
        return legacyProject(
                targetMonth.getMonthValue(), targetMonth.getYear());
    }

    /**
     * Rebuilds the legacy day -> events map from the separated calendar response so the
     * existing projection tests can keep validating the scheduling algorithm.
     */
    private Map<LocalDate, List<ProjectionEventDTO>> legacyProject(int month, int year) {
        CalendarProjectionResponseDTO response =
                projectionService.projectStudySchedule(user.getId(), month, year);
        Map<LocalDate, List<ProjectionEventDTO>> projection = new TreeMap<>();

        for (StudyProjectionDTO projectionEvent : response.getStudyProjections()) {
            projection.computeIfAbsent(projectionEvent.getDate(), k -> new ArrayList<>())
                    .add(ProjectionEventDTO.builder()
                            .type(ProjectionEventDTO.Type.STUDY)
                            .subject(projectionEvent.getSubject())
                            .subjectColor(projectionEvent.getSubjectColor())
                            .priority(projectionEvent.getPriority())
                            .order(projectionEvent.getOrder())
                            .nextTopic(projectionEvent.getNextTopic())
                            .status(ProjectionEventDTO.Status.PENDING)
                            .build());
        }

        for (ReviewCalendarDTO review : response.getReviews()) {
            LocalDate date = review.getDate() != null ? review.getDate() : review.getScheduledDate();
            if (date == null) {
                continue;
            }
            projection.computeIfAbsent(date, k -> new ArrayList<>())
                    .add(ProjectionEventDTO.builder()
                            .type(ProjectionEventDTO.Type.REVIEW)
                            .subject(review.getSubject())
                            .subjectColor(review.getSubjectColor())
                            .nextTopic(review.getTopic())
                            .priority(review.getReviewLevel())
                            .status("COMPLETED".equals(review.getStatus())
                                    ? ProjectionEventDTO.Status.STUDIED
                                    : ProjectionEventDTO.Status.PENDING)
                            .build());
        }

        for (MockExamCalendarDTO mockExam : response.getMockExams()) {
            LocalDate date = mockExam.getDate() != null ? mockExam.getDate() : mockExam.getExamDate();
            if (date == null) {
                continue;
            }
            projection.computeIfAbsent(date, k -> new ArrayList<>())
                    .add(ProjectionEventDTO.builder()
                            .type(ProjectionEventDTO.Type.MOCK_EXAM)
                            .status(ProjectionEventDTO.Status.PENDING)
                            .build());
        }

        for (MockExamCalendarDTO completed : response.getCompletedMockExams()) {
            LocalDate date = completed.getDate() != null ? completed.getDate() : completed.getExamDate();
            if (date == null) {
                continue;
            }
            projection.computeIfAbsent(date, k -> new ArrayList<>())
                    .add(ProjectionEventDTO.builder()
                            .type(ProjectionEventDTO.Type.MOCK_EXAM)
                            .status(ProjectionEventDTO.Status.STUDIED)
                            .build());
        }

        return projection;
    }

    @Test
    void excludesNonSelectedStudyDays() {
        Set<DayOfWeek> available = Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        saveConfig(2, available, false, null);
        createSubject("Matéria A", 3);
        createSubject("Matéria B", 2);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        assertFalse(projection.isEmpty());
        assertTrue(projection.keySet().stream().allMatch(date -> available.contains(date.getDayOfWeek())),
                "apenas dias de estudo selecionados devem aparecer na projeção");
        assertTrue(projection.keySet().stream()
                .allMatch(date -> date.getMonthValue() == targetMonth.getMonthValue()
                        && date.getYear() == targetMonth.getYear()),
                "todas as datas projetadas devem pertencer ao mês alvo");
    }

    @Test
    void simulationDayContainsOnlyMockExam() {
        Set<DayOfWeek> available = Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        saveConfig(2, available, true, DayOfWeek.FRIDAY);
        createSubject("Matéria A", 3);
        createSubject("Matéria B", 2);
        createSubject("Matéria C", 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        assertFalse(projection.isEmpty());
        long fridays = 0;
        long regularDays = 0;
        for (Map.Entry<LocalDate, List<ProjectionEventDTO>> entry : projection.entrySet()) {
            if (entry.getKey().getDayOfWeek() == DayOfWeek.FRIDAY) {
                fridays++;
                assertEquals(1, entry.getValue().size());
                ProjectionEventDTO event = entry.getValue().get(0);
                assertEquals(ProjectionEventDTO.Type.MOCK_EXAM, event.getType());
                assertNull(event.getSubject());
            } else {
                regularDays++;
                assertTrue(entry.getValue().size() <= 2);
                assertTrue(entry.getValue().stream()
                        .allMatch(event -> event.getType() == ProjectionEventDTO.Type.STUDY));
            }
        }
        assertTrue(fridays > 0, "deve existir ao menos uma sexta-feira de simulado no mês");
        assertTrue(regularDays > 0, "deve existir ao menos um dia regular de estudo no mês");
    }

    @Test
    void simulationDayOutsideAvailableWeekDaysIsIgnored() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY), true, DayOfWeek.FRIDAY);
        createSubject("Matéria A", 3);
        createSubject("Matéria B", 2);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        assertFalse(projection.isEmpty());
        assertTrue(projection.keySet().stream().allMatch(date -> date.getDayOfWeek() == DayOfWeek.MONDAY));
        assertTrue(projection.values().stream()
                .flatMap(List::stream)
                .noneMatch(event -> event.getType() == ProjectionEventDTO.Type.MOCK_EXAM));
    }

    @Test
    void simulationDisabledProjectsRegularSubjects() {
        saveConfig(2, Set.of(DayOfWeek.FRIDAY), false, DayOfWeek.FRIDAY);
        createSubject("Matéria A", 3);
        createSubject("Matéria B", 2);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        assertFalse(projection.isEmpty());
        assertTrue(projection.values().stream()
                .flatMap(List::stream)
                .noneMatch(event -> event.getType() == ProjectionEventDTO.Type.MOCK_EXAM));
        assertTrue(projection.values().stream()
                .allMatch(events -> events.size() == 2
                        && events.stream().allMatch(event -> event.getType() == ProjectionEventDTO.Type.STUDY)));
    }

    @Test
    void respectsSubjectsPerDayLimit() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY), false, null);
        createSubject("Matéria A", 3);
        createSubject("Matéria B", 3);
        createSubject("Matéria C", 2);
        createSubject("Matéria D", 2);
        createSubject("Matéria E", 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        assertFalse(projection.isEmpty());
        assertTrue(projection.values().stream().allMatch(events -> events.size() == 2),
                "cada dia de estudo deve ter exatamente o limite configurado quando há matérias suficientes");
    }

    @Test
    void prioritizesHigherPrioritySubjectsWhenCapacityIsLimited() {
        saveConfig(1, Set.of(DayOfWeek.MONDAY), false, null);
        createSubject("Baixa", 1);
        createSubject("Alta", 3);
        createSubject("Média", 2);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        assertFalse(projection.isEmpty());
        for (List<ProjectionEventDTO> events : projection.values()) {
            assertEquals(1, events.size());
        }
        Map<String, Long> counts = countBySubject(projection);
        assertEquals(3, counts.size(), "todas as matérias devem aparecer no mês");
        assertTrue(counts.get("Alta") > counts.get("Média"), "prioridade alta deve aparecer mais");
        assertTrue(counts.get("Alta") > counts.get("Baixa"), "prioridade alta deve aparecer mais");
    }

    @Test
    void includesAllSubjectsDuringMonthWhenCapacityAllows() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), false, null);
        createSubject("A", 3);
        createSubject("B", 2);
        createSubject("C", 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        Set<String> namesInMonth = projection.values().stream()
                .flatMap(List::stream)
                .filter(e -> e.getSubject() != null)
                .map(e -> e.getSubject().getName())
                .collect(Collectors.toSet());
        assertEquals(Set.of("A", "B", "C"), namesInMonth,
                "todas as matérias devem ser incluídas no mês quando há vagas suficientes");
    }

    @Test
    void distributesExtraSlotsToHigherPrioritySubjects() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), false, null);
        createSubject("Alta", 3);
        createSubject("Média", 2);
        createSubject("Baixa", 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        Map<String, Long> counts = countBySubject(projection);
        assertEquals(3, counts.size(), "todas as matérias devem aparecer no mês");
        assertTrue(counts.get("Alta") > counts.get("Média"), "prioridade alta deve ter mais sessões no mês");
        assertTrue(counts.get("Média") > counts.get("Baixa"), "prioridade intermediária deve ter mais que a baixa");
    }

    @Test
    void priorityDefinesMonthlyFrequencyOfSubjects() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), false, null);
        createSubject("Alta", 3);
        createSubject("Media", 2);
        createSubject("Baixa", 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        Map<String, Long> counts = countBySubject(projection);
        assertEquals(3, counts.size(), "todas as matérias devem aparecer no mês");
        assertTrue(counts.get("Alta") > counts.get("Media"), "alta prioridade deve ter mais sessões no mês");
        assertTrue(counts.get("Media") > counts.get("Baixa"), "prioridade intermediária deve ter mais que a baixa");
    }

    @Test
    void doesNotRepeatSubjectOnSameDay() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), false, null);
        createSubject("A", 3);
        createSubject("B", 2);
        createSubject("C", 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        for (List<ProjectionEventDTO> events : projection.values()) {
            Set<UUID> ids = events.stream()
                    .filter(e -> e.getSubject() != null)
                    .map(e -> e.getSubject().getId())
                    .collect(Collectors.toSet());
            assertEquals(events.size(), ids.size(), "não deve repetir a mesma matéria no mesmo dia");
        }
    }

    @Test
    void invalidMonthThrowsBusinessException() {
        assertThrows(BusinessException.class,
                () -> projectionService.projectStudySchedule(user.getId(), 0, 2026));
        assertThrows(BusinessException.class,
                () -> projectionService.projectStudySchedule(user.getId(), 13, 2026));
    }

    @Test
    void noActiveSubjectsReturnsEmptyProjection() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY), false, null);
        SubjectEntity inactive = createSubject("Inativa", 3);
        inactive.setActive(false);
        subjectRepository.saveAndFlush(inactive);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        assertTrue(projection.isEmpty());
    }

    @Test
    void higherPrioritySubjectsGetMoreSessionsThanLowerPriority() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY), false, null);
        createSubject("Alta", 3);
        createSubject("Normal", 2);
        createSubject("Baixa", 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        Map<String, Long> counts = countBySubject(projection);
        assertEquals(3, counts.size(), "todas as matérias devem aparecer no mês");
        assertTrue(counts.get("Alta") > counts.get("Normal"), "prioridade alta deve ter mais sessões no mês");
        assertTrue(counts.get("Normal") > counts.get("Baixa"), "prioridade normal deve ter mais que a baixa");
    }

    @Test
    void subjectsDoNotConcentrateOnConsecutiveDaysWhenPossible() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY), false, null);
        createSubject("A", 3);
        createSubject("B", 3);
        createSubject("C", 3);
        createSubject("D", 3);
        createSubject("E", 3);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        boolean foundFullWeek = false;
        for (List<LocalDate> weekDays : groupByWeek(projection).values()) {
            if (weekDays.size() != 5) {
                continue;
            }
            foundFullWeek = true;

            Map<String, List<LocalDate>> daysBySubject = new HashMap<>();
            for (LocalDate date : weekDays) {
                for (ProjectionEventDTO event : projection.get(date)) {
                    if (event.getSubject() != null) {
                        daysBySubject.computeIfAbsent(event.getSubject().getName(), k -> new ArrayList<>()).add(date);
                    }
                }
            }

            daysBySubject.forEach((subjectName, dates) -> {
                dates.sort(Comparator.naturalOrder());
                for (int i = 1; i < dates.size(); i++) {
                    long diffDays = java.time.temporal.ChronoUnit.DAYS.between(dates.get(i - 1), dates.get(i));
                    assertTrue(diffDays > 1,
                            "matéria " + subjectName + " deve aparecer em dias não consecutivos, mas apareceu em " + dates);
                }
            });
        }
        assertTrue(foundFullWeek, "deve existir ao menos uma semana completa (segunda a sexta) no mês");
    }

    @Test
    void dailySlotsRemainBalancedWithinLimit() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), false, null);
        createSubject("Alta", 3);
        createSubject("Normal", 2);
        createSubject("Baixa", 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        for (Map.Entry<LocalDate, List<ProjectionEventDTO>> entry : projection.entrySet()) {
            assertTrue(entry.getValue().size() <= 2,
                    "dia " + entry.getKey() + " tem " + entry.getValue().size() + " materias, limite é 2");
        }
    }

    @Test
    void monthlyDistributionIncludesAllSubjectsWhenWeeklyCapacityIsInsufficient() {
        saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), false, null);
        createSubject("A", 3);
        createSubject("B", 2);
        createSubject("C", 2);
        createSubject("D", 1);
        createSubject("E", 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        assertFalse(projection.isEmpty());
        for (List<ProjectionEventDTO> events : projection.values()) {
            assertEquals(2, events.size(), "cada dia deve respeitar o limite de 2 matérias");
        }
        Set<String> namesInMonth = projection.values().stream()
                .flatMap(List::stream)
                .filter(e -> e.getSubject() != null)
                .map(e -> e.getSubject().getName())
                .collect(Collectors.toSet());
        assertEquals(5, namesInMonth.size(), "nenhuma matéria deve ficar de fora no mês");
    }

    @Test
    void recentlyStudiedSubjectsReceiveLessSessionsThanNeglectedOnes() {
        saveConfig(1, Set.of(DayOfWeek.MONDAY), false, null);
        SubjectEntity recent = createSubject("Recente", 2);
        SubjectEntity neglected = createSubject("Antigo", 2);

        createStudySession(recent, LocalDate.now().minusDays(1));
        createStudySession(neglected, LocalDate.now().minusDays(60));

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        Map<String, Long> counts = countBySubject(projection);
        assertTrue(counts.containsKey("Recente") && counts.containsKey("Antigo"),
                "ambas as matérias devem aparecer no mês");
        assertTrue(counts.get("Antigo") > counts.get("Recente"),
                "matéria estudada há muito tempo deve ter mais sessões que a estudada recentemente");
    }

    @Test
    void reviewAppearsOnScheduledDateWithSubjectAndTopic() {
        StudyConfigEntity config = saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY), false, null);
        config.setReviewsPerDay(5);
        configRepository.saveAndFlush(config);

        SubjectEntity subject = createSubject("Matéria Revisão", 3);
        TopicEntity topic = topicRepository.findBySubjectId(subject.getId()).get(0);
        LocalDate scheduled = targetMonth.withDayOfMonth(15);
        while (scheduled.getDayOfWeek() == DayOfWeek.SATURDAY
                || scheduled.getDayOfWeek() == DayOfWeek.SUNDAY) {
            scheduled = scheduled.plusDays(1);
        }

        createReview(subject, scheduled, 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        List<ProjectionEventDTO> events = projection.get(scheduled);
        assertNotNull(events, "a data agendada da revisão deve aparecer na projeção");
        ProjectionEventDTO reviewEvent = events.stream()
                .filter(e -> e.getType() == ProjectionEventDTO.Type.REVIEW)
                .findFirst()
                .orElseThrow();
        assertEquals(subject.getId(), reviewEvent.getSubject().getId());
        assertEquals(topic.getId(), reviewEvent.getNextTopic().getId());
    }

    @Test
    void overdueReviewAppearsAsPriorityOnToday() {
        StudyConfigEntity config = saveConfig(2, Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY), false, null);
        config.setReviewsPerDay(5);
        configRepository.saveAndFlush(config);

        SubjectEntity overdueSubject = createSubject("Vencida", 3);
        SubjectEntity dueTodaySubject = createSubject("Vence Hoje", 2);
        LocalDate today = LocalDate.now();

        createReview(overdueSubject, today.minusDays(2), 1);
        createReview(dueTodaySubject, today, 1);

        Map<LocalDate, List<ProjectionEventDTO>> projection =
                legacyProject(today.getMonthValue(), today.getYear());

        List<ProjectionEventDTO> events = projection.get(today);
        assertNotNull(events, "o dia atual deve estar presente na projeção");
        List<ProjectionEventDTO> reviewEvents = events.stream()
                .filter(e -> e.getType() == ProjectionEventDTO.Type.REVIEW)
                .toList();
        assertEquals(2, reviewEvents.size(), "as duas revisões devem aparecer no dia atual");
        assertEquals(overdueSubject.getId(), reviewEvents.get(0).getSubject().getId(),
                "a revisão vencida deve aparecer antes da revisão agendada para hoje");
    }

    @Test
    void reviewsPerDayLimitIsRespected() {
        saveConfig(1, Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY), false, null);
        StudyConfigEntity config = configRepository.findByUserId(user.getId()).orElseThrow();
        config.setReviewsPerDay(2);
        configRepository.saveAndFlush(config);

        LocalDate scheduled = targetMonth.withDayOfMonth(15);
        while (scheduled.getDayOfWeek() == DayOfWeek.SATURDAY
                || scheduled.getDayOfWeek() == DayOfWeek.SUNDAY) {
            scheduled = scheduled.plusDays(1);
        }

        for (int i = 0; i < 4; i++) {
            SubjectEntity subject = createSubject("Revisão " + i, i % 3 + 1);
            createReview(subject, scheduled, 1);
        }

        Map<LocalDate, List<ProjectionEventDTO>> projection = project();

        List<ProjectionEventDTO> events = projection.get(scheduled);
        assertNotNull(events);
        long reviewCount = events.stream()
                .filter(e -> e.getType() == ProjectionEventDTO.Type.REVIEW)
                .count();
        assertEquals(2, reviewCount, "o limite de revisões por dia deve ser respeitado");
    }

    private ReviewEntity createReview(SubjectEntity subject, LocalDate scheduledDate, int level) {
        TopicEntity topic = topicRepository.findBySubjectId(subject.getId()).get(0);
        ReviewEntity review = new ReviewEntity();
        review.setUser(user);
        review.setTopic(topic);
        review.setScheduledDate(scheduledDate);
        review.setReviewLevel(level);
        review.setStatus(ReviewEntity.ReviewStatus.PENDING);
        return reviewRepository.saveAndFlush(review);
    }

    private Map<LocalDate, List<LocalDate>> groupByWeek(Map<LocalDate, List<ProjectionEventDTO>> projection) {
        Map<LocalDate, List<LocalDate>> groups = new TreeMap<>();
        for (LocalDate date : projection.keySet()) {
            LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            groups.computeIfAbsent(monday, key -> new ArrayList<>()).add(date);
        }
        return groups;
    }
}
