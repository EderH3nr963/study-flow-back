package com.example.demo.services;

import com.example.demo.dto.request.StudySessionRequestDTO;
import com.example.demo.dto.response.StudySessionResponseDTO;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.entities.StudyConfigEntity;
import com.example.demo.mapper.StudySessionMapper;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.StudySessionRepository;
import com.example.demo.repositories.TopicRepository;
import com.example.demo.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudySessionService {

    private static final int DEFAULT_STUDY_SESSIONS_PER_DAY = 3;

    @Value("${app.timezone:America/Sao_Paulo}")
    private String timezone = "America/Sao_Paulo";

    private final StudySessionRepository studySessionRepository;
    private final StudyConfigRepository configRepository;
    private final UserRepository userRepository;
    private final TopicRepository topicRepository;
    private final ReviewService reviewService;
    private final MockExamService mockExamService;

    @Transactional
    public StudySessionResponseDTO create(UUID userId, StudySessionRequestDTO request) {
        // A rota genérica só permite criar sessões normais de estudo (tipo STUDY).
        if (request.getSessionType() != null
                && request.getSessionType() != StudySessionEntity.SessionType.STUDY) {
            throw new BusinessException("Apenas sessões de estudo do tipo STUDY podem ser criadas por esta rota. "
                    + "Use /api/reviews/{id}/complete para revisões e /api/mock-exams/{id}/complete para simulados.");
        }

        if (request.getSubjectId() == null) {
            throw new BusinessException("A matéria é obrigatória");
        }
        if (request.getTopicId() == null) {
            throw new BusinessException("O tópico é obrigatório");
        }

        // Bloqueia a linha do usuário para serializar validação de limite diário
        // e evitar que requisições simultâneas ultrapassem o limite.
        userRepository.findByIdWithLock(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));

        enforceDailyStudyLimit(userId);

        TopicEntity topic = findAndVerifyMainTopic(userId, request.getTopicId());
        if (!Boolean.TRUE.equals(topic.getSubject().getActive())) {
            throw new BusinessException("Não é possível registrar sessão de estudo para uma matéria arquivada");
        }
        validateSubjectMatchesTopic(request.getSubjectId(), topic);
        validateQuestionCounts(request.getTotalQuestions(), request.getCorrectQuestions(), request.getIncorrectQuestions());

        StudySessionEntity session = new StudySessionEntity();
        session.setUser(topic.getSubject().getUser());
        session.setSubject(topic.getSubject());
        session.setTopic(topic);
        session.setStartedAt(request.getStartedAt());
        session.setFinishedAt(request.getFinishedAt());
        session.setActualDuration(request.getActualDuration());
        session.setPlannedDuration(request.getPlannedDuration());
        session.setTotalQuestions(request.getTotalQuestions());
        session.setCorrectQuestions(request.getCorrectQuestions());
        session.setIncorrectQuestions(request.getIncorrectQuestions());
        session.setNotes(request.getNotes());
        session.setSessionType(StudySessionEntity.SessionType.STUDY);

        StudySessionEntity saved = studySessionRepository.saveAndFlush(session);
        topic.setStudied(true);
        topicRepository.saveAndFlush(topic);

        // Sessões de estudo iniciam o ciclo de revisões com o nível 1 (+1 dia)
        if (saved.getSessionType() == StudySessionEntity.SessionType.STUDY) {
            reviewService.generateInitialReview(saved.getUser(), topic, saved);
        }

        return StudySessionMapper.toResponseDTO(saved);
    }

    @Transactional
    public StudySessionResponseDTO update(UUID userId, UUID sessionId, StudySessionRequestDTO request) {
        StudySessionEntity session = findAndVerifySession(userId, sessionId);

        TopicEntity effectiveTopic = session.getTopic();
        if (request.getTopicId() != null
                && (effectiveTopic == null || !effectiveTopic.getId().equals(request.getTopicId()))) {
            effectiveTopic = findAndVerifyMainTopic(userId, request.getTopicId());
            session.setTopic(effectiveTopic);
            session.setSubject(effectiveTopic.getSubject());
            session.setUser(effectiveTopic.getSubject().getUser());
        }

        if (request.getStartedAt() != null) {
            session.setStartedAt(request.getStartedAt());
        }
        if (request.getFinishedAt() != null) {
            session.setFinishedAt(request.getFinishedAt());
        }
        if (request.getActualDuration() != null) {
            session.setActualDuration(request.getActualDuration());
        }
        if (request.getPlannedDuration() != null) {
            session.setPlannedDuration(request.getPlannedDuration());
        }
        if (request.getTotalQuestions() != null) {
            session.setTotalQuestions(request.getTotalQuestions());
        }
        if (request.getCorrectQuestions() != null) {
            session.setCorrectQuestions(request.getCorrectQuestions());
        }
        if (request.getIncorrectQuestions() != null) {
            session.setIncorrectQuestions(request.getIncorrectQuestions());
        }
        if (request.getNotes() != null) {
            session.setNotes(request.getNotes());
        }
        if (request.getSessionType() != null
                && request.getSessionType() != StudySessionEntity.SessionType.STUDY) {
            throw new BusinessException("Esta rota permite somente sessões do tipo STUDY");
        }

        if (request.getSubjectId() != null) {
            if (effectiveTopic == null) {
                throw new BusinessException("O tópico é obrigatório para validar a matéria");
            }
            validateSubjectMatchesTopic(request.getSubjectId(), effectiveTopic);
        }

        validateQuestionCounts(session.getTotalQuestions(), session.getCorrectQuestions(), session.getIncorrectQuestions());

        StudySessionEntity saved = studySessionRepository.saveAndFlush(session);
        return StudySessionMapper.toResponseDTO(saved);
    }

    @Transactional(readOnly = true)
    public List<StudySessionResponseDTO> list(UUID userId) {
        return studySessionRepository.findByUserIdWithDetails(userId).stream()
                .map(StudySessionMapper::toResponseDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<StudySessionEntity>> loadSessionsByDate(
            UUID userId, LocalDate start, LocalDate end) {
        List<StudySessionEntity> sessions = studySessionRepository.findAllSessionsInRangeWithoutTypeReview(
                userId, start.atStartOfDay(), end.plusDays(1).atStartOfDay());

        Map<LocalDate, List<StudySessionEntity>> sessionsByDate = new HashMap<>();
        for (StudySessionEntity session : sessions) {
            if (session.getCreatedAt() == null) {
                continue;
            }
            LocalDate date = session.getCreatedAt().toLocalDate();
            sessionsByDate.computeIfAbsent(date, key -> new ArrayList<>()).add(session);
        }
        return sessionsByDate;
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<StudySessionEntity>> loadSessionsByDateRaw(
            UUID userId, LocalDate start, LocalDate end) {
        return loadSessionsByDate(userId, start, end);
    }

    @Transactional(readOnly = true)
    public Map<UUID, LocalDate> loadLastStudyDates(UUID userId, LocalDateTime referenceDate) {
        Map<UUID, LocalDate> lastStudyDates = new HashMap<>();
        List<StudySessionRepository.SubjectLastStudy> rows = studySessionRepository
                .findLastStudyDates(userId, referenceDate);
        for (StudySessionRepository.SubjectLastStudy row : rows) {
            if (row.getSubjectId() != null && row.getLastStudyDate() != null) {
                lastStudyDates.put(row.getSubjectId(), row.getLastStudyDate().toLocalDate());
            }
        }
        return lastStudyDates;
    }

    @Transactional(readOnly = true)
    public StudySessionResponseDTO getById(UUID userId, UUID sessionId) {
        return StudySessionMapper.toResponseDTO(findAndVerifySession(userId, sessionId));
    }

    @Transactional
    public void delete(UUID userId, UUID sessionId) {
        StudySessionEntity session = findAndVerifySession(userId, sessionId);

        // Desfaz vínculos com revisões e simulados, devolvendo-os ao estado de agendamento.
        reviewService.detachFromSession(session.getId());
        mockExamService.detachFromSession(session.getId());

        studySessionRepository.delete(session);
    }

    private void enforceDailyStudyLimit(UUID userId) {
        StudyConfigEntity config = configRepository.findByUserId(userId).orElse(null);
        int limit = config != null && config.getSubjectsPerDay() != null
                ? config.getSubjectsPerDay()
                : DEFAULT_STUDY_SESSIONS_PER_DAY;

        if (limit <= 0) {
            throw new BusinessException("O limite diário de sessões de estudo está desativado para este usuário");
        }

        LocalDate today = LocalDate.now(ZoneId.of(timezone));
        Long count = studySessionRepository.countByUserIdAndDateRange(
                userId, today.atStartOfDay(), today.plusDays(1).atStartOfDay());

        if (count != null && count >= limit) {
            throw new BusinessException("Limite diário de sessões de estudo atingido. "
                    + "O limite configurado é de " + limit + " sessão(ões) por dia.");
        }
    }

    private StudySessionEntity findAndVerifySession(UUID userId, UUID sessionId) {
        StudySessionEntity session = studySessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Sessão de estudo não encontrada"));
        if (session.getUser() == null || !session.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Acesso negado à sessão de estudo");
        }
        return session;
    }

    private TopicEntity findAndVerifyMainTopic(UUID userId, UUID topicId) {
        TopicEntity topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("Tópico não encontrado"));
        if (!topic.getSubject().getUser().getId().equals(userId)) {
            throw new ForbiddenException("Acesso negado ao tópico");
        }
        return topic;
    }

    private void validateSubjectMatchesTopic(UUID subjectId, TopicEntity topic) {
        if (subjectId == null) {
            return;
        }
        if (!topic.getSubject().getId().equals(subjectId)) {
            throw new BusinessException("O tópico informado não pertence à matéria selecionada");
        }
    }

    private void validateQuestionCounts(Integer total, Integer correct, Integer incorrect) {
        if (total == null) {
            return;
        }
        if (correct != null && correct > total) {
            throw new BusinessException("A quantidade de questões corretas não pode exceder o total de questões");
        }
        if (incorrect != null && incorrect > total) {
            throw new BusinessException("A quantidade de questões incorretas não pode exceder o total de questões");
        }
        int sum = (correct != null ? correct : 0) + (incorrect != null ? incorrect : 0);
        if (sum > total) {
            throw new BusinessException("A soma de questões corretas e incorretas não pode exceder o total de questões");
        }
    }
}