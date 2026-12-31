package com.example.demo.services;

import com.example.demo.dto.request.MockExamCompletionRequestDTO;
import com.example.demo.dto.request.MockExamRequestDTO;
import com.example.demo.dto.response.MockExamCalendarDTO;
import com.example.demo.entities.MockExamEntity;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.mapper.ProjectionMapper;
import com.example.demo.repositories.MockExamRepository;
import com.example.demo.repositories.StudySessionRepository;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MockExamService {

    private final MockExamRepository mockExamRepository;
    private final StudySessionRepository studySessionRepository;
    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;

    @Transactional
    public MockExamCalendarDTO schedule(UUID userId, MockExamRequestDTO request) {
        UserEntity user = findAndVerifyUser(userId);

        MockExamEntity mockExam = new MockExamEntity();
        mockExam.setUser(user);
        mockExam.setTitle(request.getTitle());
        mockExam.setDescription(request.getDescription());
        mockExam.setExamDate(request.getExamDate());
        mockExam.setStartTime(request.getStartTime());
        mockExam.setEndTime(request.getEndTime());
        mockExam.setBoard(request.getBoard());
        mockExam.setNotice(request.getNotice());
        mockExam.setNotes(request.getNotes());
        mockExam.setStatus("PENDING");

        return ProjectionMapper.toMockExamCalendarDTO(mockExamRepository.saveAndFlush(mockExam));
    }

    @Transactional
    public MockExamCalendarDTO complete(UUID userId, UUID mockExamId, MockExamCompletionRequestDTO request) {
        MockExamEntity mockExam = findAndVerifyMockExam(userId, mockExamId);

        if (mockExam.isCompleted()) {
            throw new BusinessException("O simulado já foi concluído");
        }

        validateQuestionCounts(request.getTotalQuestions(), request.getCorrectQuestions(),
                request.getIncorrectQuestions(), request.getBlankAnswers());

        StudySessionEntity session = createMockExamSession(mockExam.getUser(), request);
        mockExam.setStudySession(session);
        mockExam.setBlankAnswers(request.getBlankAnswers());
        mockExam.setScore(request.getScore());
        mockExam.setStatus("COMPLETED");

        return ProjectionMapper.toMockExamCalendarDTO(mockExamRepository.saveAndFlush(mockExam));
    }

    @Transactional(readOnly = true)
    public List<MockExamCalendarDTO> list(UUID userId) {
        return mockExamRepository.findByUserId(userId).stream()
                .map(ProjectionMapper::toMockExamCalendarDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MockExamCalendarDTO getById(UUID userId, UUID mockExamId) {
        return ProjectionMapper.toMockExamCalendarDTO(findAndVerifyMockExam(userId, mockExamId));
    }

    /**
     * Remove o vínculo de execução quando a sessão de estudo associada é excluída,
     * devolvendo o simulado ao estado de agendamento e limpando resultados que
     * dependiam da sessão. O agendamento em si é preservado.
     */
    @Transactional
    public void detachFromSession(UUID sessionId) {
        MockExamEntity mockExam = mockExamRepository.findByStudySessionId(sessionId);
        if (mockExam == null) {
            return;
        }
        mockExam.setStudySession(null);
        mockExam.setStatus("PENDING");
        mockExam.setBlankAnswers(null);
        mockExam.setScore(null);
        mockExamRepository.save(mockExam);
    }

    private StudySessionEntity createMockExamSession(UserEntity user, MockExamCompletionRequestDTO request) {
        StudySessionEntity session = new StudySessionEntity();
        session.setUser(user);
        session.setSubject(resolveSubjectForSession(user));
        session.setSessionType(StudySessionEntity.SessionType.MOCK_EXAM);
        session.setStartedAt(request.getStartedAt());
        session.setFinishedAt(request.getFinishedAt());
        session.setActualDuration(request.getActualDuration());
        session.setPlannedDuration(request.getPlannedDuration());
        session.setTotalQuestions(request.getTotalQuestions());
        session.setCorrectQuestions(request.getCorrectQuestions());
        session.setIncorrectQuestions(request.getIncorrectQuestions());
        session.setNotes(request.getNotes());
        return studySessionRepository.saveAndFlush(session);
    }

    /**
     * Simulados não são vinculados a uma matéria específica. Quando possível,
     * associa a matéria estudada mais recentemente para manter os dados comuns
     * da sessão consistentes. Caso o usuário não possua matérias, a sessão fica
     * sem matéria (coluna nullable).
     */
    private SubjectEntity resolveSubjectForSession(UserEntity user) {
        List<StudySessionRepository.SubjectLastStudy> rows =
                studySessionRepository.findLastStudyDates(user.getId(), LocalDateTime.now());

        return rows.stream()
                .filter(row -> row.getSubjectId() != null && row.getLastStudyDate() != null)
                .max(Comparator.comparing(StudySessionRepository.SubjectLastStudy::getLastStudyDate))
                .flatMap(row -> subjectRepository.findById(row.getSubjectId()))
                .orElseGet(() -> subjectRepository.findByUserId(user.getId()).stream()
                        .findFirst()
                        .orElse(null));
    }

    private UserEntity findAndVerifyUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }

    private MockExamEntity findAndVerifyMockExam(UUID userId, UUID mockExamId) {
        MockExamEntity mockExam = mockExamRepository.findById(mockExamId)
                .orElseThrow(() -> new ResourceNotFoundException("Simulado não encontrado"));
        if (mockExam.getUser() == null || !mockExam.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Acesso negado ao simulado");
        }
        return mockExam;
    }

    private void validateQuestionCounts(Integer total, Integer correct, Integer incorrect, Integer blank) {
        if (total == null) {
            return;
        }
        if (correct != null && correct > total) {
            throw new BusinessException("A quantidade de questões corretas não pode exceder o total de questões");
        }
        if (incorrect != null && incorrect > total) {
            throw new BusinessException("A quantidade de questões incorretas não pode exceder o total de questões");
        }
        if (blank != null && blank > total) {
            throw new BusinessException("A quantidade de questões em branco não pode exceder o total de questões");
        }
        int sum = (correct != null ? correct : 0)
                + (incorrect != null ? incorrect : 0)
                + (blank != null ? blank : 0);
        if (sum > total) {
            throw new BusinessException("A soma de questões corretas, incorretas e em branco não pode exceder o total de questões");
        }
    }
}