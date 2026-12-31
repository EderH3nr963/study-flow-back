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
import com.example.demo.repositories.MockExamRepository;
import com.example.demo.repositories.StudySessionRepository;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MockExamServiceTest {

    @Mock
    private MockExamRepository mockExamRepository;
    @Mock
    private StudySessionRepository studySessionRepository;
    @Mock
    private SubjectRepository subjectRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private MockExamService mockExamService;

    private UUID userId;
    private UserEntity user;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        user = new UserEntity();
        user.setId(userId);
        user.setEmail("user@example.com");
    }

    @Test
    void schedule_ShouldPersistPendingMockExam() {
        MockExamRequestDTO request = new MockExamRequestDTO();
        request.setTitle("Simulado ENEM");
        request.setDescription("Prova completa");
        request.setExamDate(LocalDate.of(2027, 2, 10));
        request.setStartTime(LocalTime.of(9, 0));
        request.setEndTime(LocalTime.of(13, 0));
        request.setBoard("INEP");
        request.setNotice("Edital 2027");
        request.setNotes("Levar caneta preta");

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(mockExamRepository.saveAndFlush(any(MockExamEntity.class))).thenAnswer(inv -> {
            MockExamEntity e = inv.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });

        MockExamCalendarDTO result = mockExamService.schedule(userId, request);

        assertNotNull(result.getId());
        assertEquals("PENDING", result.getStatus());
        assertEquals(LocalDate.of(2027, 2, 10), result.getExamDate());
        assertEquals("INEP", result.getBoard());
    }

    @Test
    void schedule_WhenUserNotFound_ThrowsResourceNotFound() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> mockExamService.schedule(userId, new MockExamRequestDTO()));
        verify(mockExamRepository, never()).saveAndFlush(any());
    }

    @Test
    void complete_ShouldCreateMockExamSessionAndMarkCompleted() {
        UUID mockExamId = UUID.randomUUID();
        MockExamEntity mockExam = new MockExamEntity();
        mockExam.setId(mockExamId);
        mockExam.setUser(user);
        mockExam.setExamDate(LocalDate.of(2027, 2, 10));
        mockExam.setStatus("PENDING");

        SubjectEntity subject = new SubjectEntity();
        subject.setId(UUID.randomUUID());
        subject.setUser(user);
        subject.setName("Matemática");

        StudySessionRepository.SubjectLastStudy lastStudy = new StudySessionRepository.SubjectLastStudy() {
            @Override
            public UUID getSubjectId() {
                return subject.getId();
            }

            @Override
            public LocalDateTime getLastStudyDate() {
                return LocalDateTime.now().minusDays(1);
            }
        };

        when(mockExamRepository.findById(mockExamId)).thenReturn(Optional.of(mockExam));
        when(studySessionRepository.findLastStudyDates(eq(userId), any(LocalDateTime.class)))
                .thenReturn(List.of(lastStudy));
        when(subjectRepository.findById(subject.getId())).thenReturn(Optional.of(subject));
        when(studySessionRepository.saveAndFlush(any(StudySessionEntity.class))).thenAnswer(inv -> {
            StudySessionEntity s = inv.getArgument(0);
            s.setId(UUID.randomUUID());
            return s;
        });
        when(mockExamRepository.saveAndFlush(any(MockExamEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        MockExamCompletionRequestDTO request = new MockExamCompletionRequestDTO();
        request.setTotalQuestions(100);
        request.setCorrectQuestions(75);
        request.setIncorrectQuestions(20);
        request.setBlankAnswers(5);
        request.setScore(75.0);
        request.setActualDuration(240);
        request.setPlannedDuration(240);
        request.setNotes("Bom ritmo");

        MockExamCalendarDTO result = mockExamService.complete(userId, mockExamId, request);

        assertEquals("COMPLETED", result.getStatus());
        assertNotNull(result.getExecution());
        assertEquals(75, result.getExecution().getCorrectQuestions());

        ArgumentCaptor<StudySessionEntity> sessionCaptor = ArgumentCaptor.forClass(StudySessionEntity.class);
        verify(studySessionRepository).saveAndFlush(sessionCaptor.capture());
        StudySessionEntity savedSession = sessionCaptor.getValue();
        assertEquals(StudySessionEntity.SessionType.MOCK_EXAM, savedSession.getSessionType());
        assertEquals(subject, savedSession.getSubject());
        assertEquals(5, mockExam.getBlankAnswers());
        assertEquals(75.0, mockExam.getScore());
    }

    @Test
    void complete_WhenAlreadyCompleted_ThrowsBusinessException() {
        UUID mockExamId = UUID.randomUUID();
        MockExamEntity mockExam = new MockExamEntity();
        mockExam.setId(mockExamId);
        mockExam.setUser(user);
        mockExam.setStatus("COMPLETED");

        when(mockExamRepository.findById(mockExamId)).thenReturn(Optional.of(mockExam));

        assertThrows(BusinessException.class,
                () -> mockExamService.complete(userId, mockExamId, new MockExamCompletionRequestDTO()));
        verify(studySessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void complete_WhenOwnedByAnotherUser_ThrowsForbiddenException() {
        UUID mockExamId = UUID.randomUUID();
        UserEntity other = new UserEntity();
        other.setId(UUID.randomUUID());

        MockExamEntity mockExam = new MockExamEntity();
        mockExam.setId(mockExamId);
        mockExam.setUser(other);
        mockExam.setStatus("PENDING");

        when(mockExamRepository.findById(mockExamId)).thenReturn(Optional.of(mockExam));

        assertThrows(ForbiddenException.class,
                () -> mockExamService.complete(userId, mockExamId, new MockExamCompletionRequestDTO()));
    }

    @Test
    void complete_WhenQuestionCountsExceedTotal_ThrowsBusinessException() {
        UUID mockExamId = UUID.randomUUID();
        MockExamEntity mockExam = new MockExamEntity();
        mockExam.setId(mockExamId);
        mockExam.setUser(user);
        mockExam.setStatus("PENDING");

        when(mockExamRepository.findById(mockExamId)).thenReturn(Optional.of(mockExam));

        MockExamCompletionRequestDTO sumTooHigh = new MockExamCompletionRequestDTO();
        sumTooHigh.setTotalQuestions(10);
        sumTooHigh.setCorrectQuestions(6);
        sumTooHigh.setIncorrectQuestions(3);
        sumTooHigh.setBlankAnswers(2);

        assertThrows(BusinessException.class,
                () -> mockExamService.complete(userId, mockExamId, sumTooHigh));

        MockExamCompletionRequestDTO correctTooHigh = new MockExamCompletionRequestDTO();
        correctTooHigh.setTotalQuestions(10);
        correctTooHigh.setCorrectQuestions(11);

        assertThrows(BusinessException.class,
                () -> mockExamService.complete(userId, mockExamId, correctTooHigh));
    }

    @Test
    void listAndGetById_ReturnsUserMockExamsAndEnforcesOwnership() {
        UUID mockExamId = UUID.randomUUID();
        MockExamEntity mockExam = new MockExamEntity();
        mockExam.setId(mockExamId);
        mockExam.setUser(user);
        mockExam.setExamDate(LocalDate.of(2027, 3, 1));
        mockExam.setStatus("PENDING");

        when(mockExamRepository.findByUserId(userId)).thenReturn(List.of(mockExam));
        when(mockExamRepository.findById(mockExamId)).thenReturn(Optional.of(mockExam));

        List<MockExamCalendarDTO> list = mockExamService.list(userId);
        assertEquals(1, list.size());
        assertEquals(mockExamId, list.get(0).getId());

        MockExamCalendarDTO found = mockExamService.getById(userId, mockExamId);
        assertEquals(mockExamId, found.getId());

        UUID otherUserId = UUID.randomUUID();
        assertThrows(ForbiddenException.class, () -> mockExamService.getById(otherUserId, mockExamId));
    }

    @Test
    void detachFromSession_RevertsCompletedMockExamToPending() {
        UUID sessionId = UUID.randomUUID();
        StudySessionEntity session = new StudySessionEntity();
        session.setId(sessionId);

        MockExamEntity mockExam = new MockExamEntity();
        mockExam.setId(UUID.randomUUID());
        mockExam.setStudySession(session);
        mockExam.setStatus("COMPLETED");
        mockExam.setBlankAnswers(4);
        mockExam.setScore(80.0);

        when(mockExamRepository.findByStudySessionId(sessionId)).thenReturn(mockExam);

        mockExamService.detachFromSession(sessionId);

        assertNull(mockExam.getStudySession());
        assertEquals("PENDING", mockExam.getStatus());
        assertNull(mockExam.getBlankAnswers());
        assertNull(mockExam.getScore());
        verify(mockExamRepository).save(mockExam);
    }

    @Test
    void detachFromSession_WhenNoMockExamLinked_DoesNothing() {
        UUID sessionId = UUID.randomUUID();
        when(mockExamRepository.findByStudySessionId(sessionId)).thenReturn(null);

        mockExamService.detachFromSession(sessionId);

        verify(mockExamRepository, never()).save(any());
    }
}
