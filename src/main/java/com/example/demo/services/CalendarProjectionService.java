package com.example.demo.services;

import com.example.demo.dto.response.CalendarProjectionResponseDTO;
import com.example.demo.dto.response.SubjectRefDTO;
import com.example.demo.dto.response.MockExamCalendarDTO;
import com.example.demo.dto.response.ReviewCalendarDTO;
import com.example.demo.dto.response.StudyProjectionDTO;
import com.example.demo.dto.response.StudySessionResponseDTO;
import com.example.demo.dto.response.TopicRefDTO;
import com.example.demo.entities.MockExamEntity;
import com.example.demo.entities.ReviewEntity;
import com.example.demo.entities.StudyConfigEntity;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.mapper.ProjectionMapper;
import com.example.demo.mapper.StudySessionMapper;
import com.example.demo.repositories.MockExamRepository;
import com.example.demo.repositories.ReviewRepository;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.projection.SubjectNextTopicProjection;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CalendarProjectionService {

    private final SubjectRepository subjectRepository;
    private final StudyConfigRepository configRepository;
    private final StudySessionService studySessionService;
    private final ReviewRepository reviewRepository;
    private final MockExamRepository mockExamRepository;

    private static final double COVERAGE_BONUS = 1000.0;
    private static final int RECENCY_HORIZON_DAYS = 30;
    private static final double MIN_RECENCY_FACTOR = 0.5;
    private static final double MAX_RECENCY_FACTOR = 1.5;
    private static final int MIN_YEAR = 1900;
    private static final int MAX_YEAR = 2100;
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("America/Sao_Paulo");

    private final ZoneId zoneId;

    public CalendarProjectionService(SubjectRepository subjectRepository,
                                     StudyConfigRepository configRepository,
                                     StudySessionService studySessionService,
                                     ReviewRepository reviewRepository,
                                     MockExamRepository mockExamRepository) {
        this(subjectRepository, configRepository, studySessionService, reviewRepository, mockExamRepository,
                DEFAULT_ZONE.getId());
    }

    @Autowired
    public CalendarProjectionService(SubjectRepository subjectRepository,
                                     StudyConfigRepository configRepository,
                                     StudySessionService studySessionService,
                                     ReviewRepository reviewRepository,
                                     MockExamRepository mockExamRepository,
                                     @Value("${app.timezone:America/Sao_Paulo}") String timezone) {
        this.subjectRepository = subjectRepository;
        this.configRepository = configRepository;
        this.studySessionService = studySessionService;
        this.reviewRepository = reviewRepository;
        this.mockExamRepository = mockExamRepository;
        this.zoneId = ZoneId.of(timezone);
    }

    @Transactional(readOnly = true)
    public CalendarProjectionResponseDTO projectStudySchedule(UUID userId, int month, int year) {
        if (month < 1 || month > 12) {
            throw new BusinessException("Mês inválido. Informe um valor entre 1 e 12");
        }
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw new BusinessException("Ano inválido. Informe um valor entre " + MIN_YEAR + " e " + MAX_YEAR);
        }

        StudyConfigEntity config = configRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuração não encontrada"));

        List<SubjectNextTopicProjection> rows =
                subjectRepository.findSubjectsWithNextTopic(userId);

        List<SubjectEntity> subjects = new ArrayList<>();
        Map<UUID, TopicRefDTO> nextTopics = new HashMap<>();
        Set<UUID> seenSubjectIds = new HashSet<>();

        for (SubjectNextTopicProjection row : rows) {
            UUID subjectId = UUID.fromString(row.getSubjectId());
            if (!seenSubjectIds.add(subjectId)) {
                continue;
            }

            SubjectEntity subject = new SubjectEntity();
            subject.setId(subjectId);
            subject.setName(row.getSubjectName());
            subject.setColor(row.getSubjectColor());
            subject.setPriority(row.getSubjectPriority());
            subjects.add(subject);

            UUID topicId = row.getTopicId() != null
                    ? UUID.fromString(row.getTopicId())
                    : null;
            nextTopics.put(subjectId, topicId != null
                    ? ProjectionMapper.toTopicRef(topicId, row.getTopicName())
                    : null);
        }

        int subjectsPerDay = config.getSubjectsPerDay() == null ? 0 : config.getSubjectsPerDay();
        int reviewsPerDay = config.getReviewsPerDay() == null ? 0 : config.getReviewsPerDay();

        LocalDate today = LocalDate.now(zoneId);
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());

        Set<DayOfWeek> availableWeekDays = config.getAvailableWeekDays() == null
                ? Collections.emptySet()
                : config.getAvailableWeekDays();

        // Revisões pendentes agrupadas por data de agendamento
        List<ReviewEntity> pendingReviews = reviewRepository.findByUserIdAndStatusWithDetails(
                userId, ReviewEntity.ReviewStatus.PENDING);

        List<ReviewEntity> overdueReviews = new ArrayList<>();
        Map<LocalDate, List<ReviewEntity>> reviewsByDate = new HashMap<>();
        for (ReviewEntity review : pendingReviews) {
            if (review.getScheduledDate() == null) {
                continue;
            }
            if (review.getScheduledDate().isBefore(today)) {
                overdueReviews.add(review);
            } else {
                reviewsByDate.computeIfAbsent(review.getScheduledDate(), k -> new ArrayList<>()).add(review);
            }
        }

        Comparator<ReviewEntity> reviewOrder = Comparator
                .comparing(ReviewEntity::getScheduledDate)
                .thenComparingInt(r -> r.getReviewLevel() == null ? 1 : r.getReviewLevel());
        overdueReviews.sort(reviewOrder);
        reviewsByDate.values().forEach(list -> list.sort(reviewOrder));

        // Sessões de estudo efetivamente realizadas (apenas tipo STUDY)
        Map<LocalDate, List<StudySessionEntity>> sessionsByDate =
                studySessionService.loadSessionsByDateRaw(userId, start, end);

        Map<LocalDate, List<StudySessionResponseDTO>> studySessionsByDate = new LinkedHashMap<>();
        for (Map.Entry<LocalDate, List<StudySessionEntity>> entry : sessionsByDate.entrySet()) {
            studySessionsByDate.put(entry.getKey(), entry.getValue().stream()
                    .map(StudySessionMapper::toResponseDTO)
                    .collect(Collectors.toList()));
        }

        // Última sessão de estudo por matéria (histórico real até hoje)
        Map<UUID, LocalDate> lastStudyDates = studySessionService.loadLastStudyDates(
                userId, today.atTime(LocalTime.MAX));
        Map<UUID, Double> effectiveWeights = calculateEffectiveWeights(subjects, lastStudyDates, today);

        // Dias já projetados -> matérias alocadas (para evitar dias consecutivos)
        Map<LocalDate, Set<UUID>> assignedByDate = new HashMap<>();
        for (SubjectEntity subject : subjects) {
            LocalDate last = lastStudyDates.get(subject.getId());
            if (last != null) {
                assignedByDate.computeIfAbsent(last, key -> new HashSet<>()).add(subject.getId());
            }
        }

        Map<UUID, Integer> monthlyCounts = new HashMap<>();
        for (SubjectEntity subject : subjects) {
            monthlyCounts.put(subject.getId(), 0);
        }

        int perDayMax = Math.min(subjectsPerDay, subjects.size());

        List<StudyProjectionDTO> studyProjections = new ArrayList<>();
        List<ReviewCalendarDTO> reviews = new ArrayList<>();
        List<MockExamCalendarDTO> mockExams = new ArrayList<>();
        List<MockExamCalendarDTO> completedMockExams = new ArrayList<>();

        // Simulados persistidos no intervalo
        List<MockExamEntity> persistedMockExams =
                mockExamRepository.findByUserIdAndExamDateBetween(userId, start, end);
        Set<LocalDate> persistedMockExamDates = new HashSet<>();
        for (MockExamEntity mockExam : persistedMockExams) {
            persistedMockExamDates.add(mockExam.getExamDate());
            MockExamCalendarDTO dto = ProjectionMapper.toMockExamCalendarDTO(mockExam);
            if (mockExam.isCompleted()) {
                completedMockExams.add(dto);
            } else {
                mockExams.add(dto);
            }
        }

        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            List<StudySessionEntity> daySessions =
                    sessionsByDate.getOrDefault(date, Collections.emptyList());

            // Dias com sessões registradas refletem o que já foi estudado
            if (!daySessions.isEmpty()) {
                Set<UUID> studiedSubjectIds = new LinkedHashSet<>();
                for (StudySessionEntity session : daySessions) {
                    SubjectEntity subject = session.getSubject();
                    if (subject != null) {
                        studiedSubjectIds.add(subject.getId());
                    }
                }

                // Projeções pendentes para completar o limite de matérias do dia (somente hoje)
                if (date.equals(today) && subjectsPerDay > 0) {
                    int studiedLimit = perDayMax > 0 ? perDayMax : Integer.MAX_VALUE;
                    int pendingSlots = Math.max(0, studiedLimit - studiedSubjectIds.size());
                    if (pendingSlots > 0) {
                        Set<UUID> previousDaySubjects = assignedByDate.getOrDefault(
                                date.minusDays(1), Collections.emptySet());
                        List<SubjectEntity> availableSubjects = subjects.stream()
                                .filter(subject -> !studiedSubjectIds.contains(subject.getId()))
                                .collect(Collectors.toList());

                        List<SubjectEntity> pendingSubjects = selectSubjectsForDay(
                                availableSubjects, effectiveWeights, monthlyCounts,
                                pendingSlots, previousDaySubjects);

                        int order = 0;
                        for (SubjectEntity subject : pendingSubjects) {
                            studyProjections.add(StudyProjectionDTO.builder()
                                    .date(date)
                                    .subject(ProjectionMapper.toSubjectRef(subject))
                                    .subjectColor(subject.getColor())
                                    .priority(subject.getPriority())
                                    .nextTopic(nextTopics.get(subject.getId()))
                                    .order(order++)
                                    .build());
                        }
                    }
                }

                registerDay(studiedSubjectIds, monthlyCounts, assignedByDate, date);

                if (!date.isBefore(today)) {
                    addReviewDay(reviews, date, today, overdueReviews, reviewsByDate, reviewsPerDay);
                }
                continue;
            }

            // Dias sem sessões: não projeta dias passados
            if (date.isBefore(today)) {
                continue;
            }

            // Dias de simulado semanal (projeção sintética)
            if (isSimulationDay(date, config)) {
                if (!persistedMockExamDates.contains(date)) {
                    mockExams.add(MockExamCalendarDTO.builder()
                            .date(date)
                            .examDate(date)
                            .status("SCHEDULED")
                            .build());
                }
                continue;
            }

            boolean isAvailableDay = availableWeekDays.contains(date.getDayOfWeek());

            if (isAvailableDay && subjectsPerDay > 0) {
                Set<UUID> previousDaySubjects = assignedByDate.getOrDefault(
                        date.minusDays(1), Collections.emptySet());
                List<SubjectEntity> chosen = selectSubjectsForDay(
                        subjects, effectiveWeights, monthlyCounts, perDayMax, previousDaySubjects);

                int order = 0;
                for (SubjectEntity subject : chosen) {
                    monthlyCounts.merge(subject.getId(), 1, Integer::sum);
                    studyProjections.add(StudyProjectionDTO.builder()
                            .date(date)
                            .subject(ProjectionMapper.toSubjectRef(subject))
                            .subjectColor(subject.getColor())
                            .priority(subject.getPriority())
                            .nextTopic(nextTopics.get(subject.getId()))
                            .order(order++)
                            .build());
                }

                Set<UUID> chosenIds = new HashSet<>();
                for (SubjectEntity subject : chosen) {
                    chosenIds.add(subject.getId());
                }
                assignedByDate.put(date, chosenIds);
            }

            addReviewDay(reviews, date, today, overdueReviews, reviewsByDate, reviewsPerDay);
        }

        // Revisões concluídas dentro do intervalo (com execução associada)
        List<ReviewCalendarDTO> completedReviews =
                reviewRepository.findByUserIdAndStatusAndScheduledDateBetween(
                                userId, ReviewEntity.ReviewStatus.COMPLETED, start, end)
                        .stream()
                        .map(ProjectionMapper::toReviewCalendarDTO)
                        .collect(Collectors.toList());
        reviews.addAll(completedReviews);

        studyProjections.sort(Comparator.comparing(StudyProjectionDTO::getDate)
                .thenComparing(p -> p.getOrder() == null ? 0 : p.getOrder()));
        reviews.sort(Comparator.comparing(ReviewCalendarDTO::getDate,
                Comparator.nullsLast(Comparator.naturalOrder())));
        mockExams.sort(Comparator.comparing(MockExamCalendarDTO::getDate,
                Comparator.nullsLast(Comparator.naturalOrder())));
        completedMockExams.sort(Comparator.comparing(MockExamCalendarDTO::getDate,
                Comparator.nullsLast(Comparator.naturalOrder())));

        return CalendarProjectionResponseDTO.builder()
                .studyProjections(studyProjections)
                .reviews(reviews)
                .studySessions(studySessionsByDate)
                .mockExams(mockExams)
                .completedMockExams(completedMockExams)
                .build();
    }

    private void registerDay(Set<UUID> studiedSubjectIds,
                             Map<UUID, Integer> monthlyCounts,
                             Map<LocalDate, Set<UUID>> assignedByDate,
                             LocalDate date) {
        for (UUID subjectId : studiedSubjectIds) {
            monthlyCounts.merge(subjectId, 1, Integer::sum);
        }
        assignedByDate.put(date, new HashSet<>(studiedSubjectIds));
    }

    private void addReviewDay(List<ReviewCalendarDTO> reviews,
                              LocalDate date,
                              LocalDate today,
                              List<ReviewEntity> overdueReviews,
                              Map<LocalDate, List<ReviewEntity>> reviewsByDate,
                              int reviewsPerDay) {
        if (reviewsPerDay <= 0) {
            return;
        }

        List<ReviewEntity> candidates = new ArrayList<>();
        if (date.equals(today)) {
            candidates.addAll(overdueReviews);
        }
        candidates.addAll(reviewsByDate.getOrDefault(date, Collections.emptyList()));

        int taken = Math.min(reviewsPerDay, candidates.size());
        for (int i = 0; i < taken; i++) {
            reviews.add(ProjectionMapper.toReviewCalendarDTO(candidates.get(i), date));
        }
    }

    private boolean isSimulationDay(LocalDate date, StudyConfigEntity config) {
        if (!Boolean.TRUE.equals(config.getWeeklyMockEnabled()) || config.getWeeklySimulationDay() == null) {
            return false;
        }
        Set<DayOfWeek> availableWeekDays = config.getAvailableWeekDays();
        if (availableWeekDays == null || !availableWeekDays.contains(date.getDayOfWeek())) {
            return false;
        }
        return date.getDayOfWeek().equals(config.getWeeklySimulationDay());
    }

    private Map<UUID, Double> calculateEffectiveWeights(
            List<SubjectEntity> subjects,
            Map<UUID, LocalDate> lastStudyDates,
            LocalDate referenceDate) {

        Map<UUID, Double> weights = new HashMap<>();
        for (SubjectEntity subject : subjects) {
            int priority = subject.getPriority() == null ? 2 : subject.getPriority();
            int clampedPriority = Math.max(1, Math.min(3, priority));

            LocalDate lastStudy = lastStudyDates.get(subject.getId());
            double recencyFactor;
            if (lastStudy == null) {
                recencyFactor = MAX_RECENCY_FACTOR;
            } else {
                long daysSince = ChronoUnit.DAYS.between(lastStudy, referenceDate);
                if (daysSince < 0) {
                    daysSince = 0;
                }
                double capped = Math.min((double) daysSince, (double) RECENCY_HORIZON_DAYS);
                recencyFactor = MIN_RECENCY_FACTOR
                        + (capped / RECENCY_HORIZON_DAYS) * (MAX_RECENCY_FACTOR - MIN_RECENCY_FACTOR);
            }

            weights.put(subject.getId(), clampedPriority * recencyFactor);
        }
        return weights;
    }

    private List<SubjectEntity> selectSubjectsForDay(
            List<SubjectEntity> subjects,
            Map<UUID, Double> effectiveWeights,
            Map<UUID, Integer> monthlyCounts,
            int perDayMax,
            Set<UUID> previousDaySubjects) {

        List<SubjectEntity> ranked = new ArrayList<>(subjects);
        ranked.sort(Comparator
                .comparingDouble((SubjectEntity s) -> calculateScore(s, effectiveWeights, monthlyCounts)).reversed()
                .thenComparing(Comparator.comparingInt(
                        (SubjectEntity s) -> s.getPriority() == null ? 2 : s.getPriority()).reversed())
                .thenComparing(s -> s.getName() == null ? "" : s.getName()));

        List<SubjectEntity> chosen = new ArrayList<>();
        Set<UUID> chosenIds = new HashSet<>();

        for (SubjectEntity subject : ranked) {
            if (chosen.size() >= perDayMax) {
                break;
            }
            if (previousDaySubjects.contains(subject.getId())) {
                continue;
            }
            chosen.add(subject);
            chosenIds.add(subject.getId());
        }

        for (SubjectEntity subject : ranked) {
            if (chosen.size() >= perDayMax) {
                break;
            }
            if (chosenIds.contains(subject.getId())) {
                continue;
            }
            chosen.add(subject);
            chosenIds.add(subject.getId());
        }

        chosen.sort(Comparator
                .comparingInt((SubjectEntity s) -> s.getPriority() == null ? 2 : s.getPriority()).reversed()
                .thenComparing(s -> s.getName() == null ? "" : s.getName()));

        return chosen;
    }

    private double calculateScore(
            SubjectEntity subject,
            Map<UUID, Double> effectiveWeights,
            Map<UUID, Integer> monthlyCounts) {

        int count = monthlyCounts.getOrDefault(subject.getId(), 0);
        double base = effectiveWeights.getOrDefault(subject.getId(), 1.0) / (count + 1);
        double coverageBonus = count == 0 ? COVERAGE_BONUS : 0.0;
        return base + coverageBonus;
    }
}