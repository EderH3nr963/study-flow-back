package com.example.demo.services;

import com.example.demo.dto.request.StudySessionRequestDTO;
import com.example.demo.entities.StudyConfigEntity;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.StudySessionRepository;
import com.example.demo.repositories.TopicRepository;
import com.example.demo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudySessionServiceTest {

    @Mock
    private StudySessionRepository studySessionRepository;
    @Mock
    private StudyConfigRepository configRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TopicRepository topicRepository;
    @Mock
    private ReviewService reviewService;
    @Mock
    private MockExamService mockExamService;

    @InjectMocks
    private StudySessionService studySessionService;

    private UUID userId;
    private UserEntity user;
    private SubjectEntity subject;
    private TopicEntity topic;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        user = new UserEntity();
        user.setId(userId);

        subject = new SubjectEntity();
        subject.setId(UUID.randomUUID());
        subject.setUser(user);
        subject.setActive(true);

        topic = new TopicEntity();
        topic.setId(UUID.randomUUID());
        topic.setSubject(subject);
    }

    @Test
    void create_WhenSessionTypeIsNotStudy_ThrowsBusinessException() {
        StudySessionRequestDTO request = new StudySessionRequestDTO();
        request.setSessionType(StudySessionEntity.SessionType.REVIEW);
        request.setSubjectId(subject.getId());
        request.setTopicId(topic.getId());

        assertThrows(BusinessException.class, () -> studySessionService.create(userId, request));
        verifyNoInteractions(userRepository);
    }

    @Test
    void create_WhenDailyLimitReached_ThrowsBusinessException() {
        StudyConfigEntity config = new StudyConfigEntity();
        config.setSubjectsPerDay(2);

        when(userRepository.findByIdWithLock(userId)).thenReturn(Optional.of(user));
        when(configRepository.findByUserId(userId)).thenReturn(Optional.of(config));
        when(studySessionRepository.countByUserIdAndDateRange(eq(userId), any(), any())).thenReturn(2L);

        StudySessionRequestDTO request = new StudySessionRequestDTO();
        request.setSubjectId(subject.getId());
        request.setTopicId(topic.getId());

        assertThrows(BusinessException.class, () -> studySessionService.create(userId, request));
        verify(studySessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_WhenSubjectArchived_ThrowsBusinessException() {
        subject.setActive(false);

        when(userRepository.findByIdWithLock(userId)).thenReturn(Optional.of(user));
        when(configRepository.findByUserId(userId)).thenReturn(Optional.empty());
        when(studySessionRepository.countByUserIdAndDateRange(eq(userId), any(), any())).thenReturn(0L);
        when(topicRepository.findById(topic.getId())).thenReturn(Optional.of(topic));

        StudySessionRequestDTO request = new StudySessionRequestDTO();
        request.setSubjectId(subject.getId());
        request.setTopicId(topic.getId());

        assertThrows(BusinessException.class, () -> studySessionService.create(userId, request));
        verify(studySessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_WhenQuestionCountsInvalid_ThrowsBusinessException() {
        when(userRepository.findByIdWithLock(userId)).thenReturn(Optional.of(user));
        when(configRepository.findByUserId(userId)).thenReturn(Optional.empty());
        when(studySessionRepository.countByUserIdAndDateRange(eq(userId), any(), any())).thenReturn(0L);
        when(topicRepository.findById(topic.getId())).thenReturn(Optional.of(topic));

        StudySessionRequestDTO request = new StudySessionRequestDTO();
        request.setSubjectId(subject.getId());
        request.setTopicId(topic.getId());
        request.setTotalQuestions(10);
        request.setCorrectQuestions(7);
        request.setIncorrectQuestions(5);

        assertThrows(BusinessException.class, () -> studySessionService.create(userId, request));
        verify(studySessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void delete_DetachesReviewsAndMockExamsBeforeDeletingSession() {
        UUID sessionId = UUID.randomUUID();
        StudySessionEntity session = new StudySessionEntity();
        session.setId(sessionId);
        session.setUser(user);

        when(studySessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

        studySessionService.delete(userId, sessionId);

        verify(reviewService).detachFromSession(sessionId);
        verify(mockExamService).detachFromSession(sessionId);
        verify(studySessionRepository).delete(session);
    }

    @Test
    void loadSessionsByDate_GroupsByCreatedAtDateAndIgnoresNullCreatedAt() {
        LocalDate day = LocalDate.of(2027, 1, 10);
        StudySessionEntity s1 = new StudySessionEntity();
        s1.setCreatedAt(day.atTime(10, 0));
        StudySessionEntity s2 = new StudySessionEntity();
        s2.setCreatedAt(null);

        when(studySessionRepository.findAllSessionsInRangeWithoutTypeReview(
                eq(userId), eq(day.atStartOfDay()), eq(day.plusDays(1).atStartOfDay())))
                .thenReturn(List.of(s1, s2));

        Map<LocalDate, List<StudySessionEntity>> result = studySessionService.loadSessionsByDate(userId, day, day);

        assertEquals(1, result.size());
        assertEquals(1, result.get(day).size());
    }
}
