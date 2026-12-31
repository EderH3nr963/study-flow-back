package com.example.demo.mapper;

import com.example.demo.dto.response.MockExamCalendarDTO;
import com.example.demo.dto.response.ProjectionEventDTO;
import com.example.demo.dto.response.ReviewCalendarDTO;
import com.example.demo.dto.response.StudyProjectionDTO;
import com.example.demo.entities.MockExamEntity;
import com.example.demo.entities.ReviewEntity;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProjectionMapperTest {

    @Test
    void toSubjectRefAndTopicRef_HandleNullSafely() {
        assertNull(ProjectionMapper.toSubjectRef(null));
        assertNull(ProjectionMapper.toTopicRef(null));
        assertNull(ProjectionMapper.toTopicRef(null, "Nome"));
    }

    @Test
    void toReviewCalendarDTO_UsesCompletedDateWhenPresentOtherwiseDisplayDate() {
        SubjectEntity subject = new SubjectEntity();
        subject.setId(UUID.randomUUID());
        subject.setName("Química");
        subject.setColor("#112233");

        TopicEntity topic = new TopicEntity();
        topic.setId(UUID.randomUUID());
        topic.setName("Estequiometria");
        topic.setSubject(subject);

        StudySessionEntity session = new StudySessionEntity();
        session.setId(UUID.randomUUID());
        session.setTotalQuestions(12);
        session.setCorrectQuestions(10);

        LocalDate scheduled = LocalDate.of(2027, 1, 10);
        LocalDate displayDate = LocalDate.of(2027, 1, 12);

        ReviewEntity pending = new ReviewEntity();
        pending.setId(UUID.randomUUID());
        pending.setTopic(topic);
        pending.setScheduledDate(scheduled);
        pending.setReviewLevel(1);
        pending.setStatus(ReviewEntity.ReviewStatus.PENDING);

        ReviewCalendarDTO pendingDto = ProjectionMapper.toReviewCalendarDTO(pending, displayDate);
        assertEquals(displayDate, pendingDto.getDate());
        assertEquals(scheduled, pendingDto.getScheduledDate());
        assertEquals("PENDING", pendingDto.getStatus());
        assertNull(pendingDto.getExecution());

        pending.setStatus(ReviewEntity.ReviewStatus.COMPLETED);
        pending.setPerformance(ReviewEntity.Performance.EASY);
        pending.setCompletedAt(LocalDateTime.of(2027, 1, 13, 14, 0));
        pending.setStudySession(session);

        ReviewCalendarDTO completedDto = ProjectionMapper.toReviewCalendarDTO(pending, displayDate);
        assertEquals(LocalDate.of(2027, 1, 13), completedDto.getDate());
        assertEquals("EASY", completedDto.getPerformance());
        assertNotNull(completedDto.getExecution());
        assertEquals(12, completedDto.getExecution().getTotalQuestions());
    }

    @Test
    void toMockExamCalendarDTO_MapsExecutionWhenPresent() {
        MockExamEntity exam = new MockExamEntity();
        exam.setId(UUID.randomUUID());
        exam.setExamDate(LocalDate.of(2027, 2, 1));
        exam.setStatus("PENDING");
        exam.setBoard("CESPE");

        MockExamCalendarDTO dto = ProjectionMapper.toMockExamCalendarDTO(exam);
        assertEquals(LocalDate.of(2027, 2, 1), dto.getDate());
        assertEquals("CESPE", dto.getBoard());
        assertNull(dto.getExecution());
    }

    @Test
    void toStudyProjectionDTO_MapsAllFields() {
        SubjectEntity subject = new SubjectEntity();
        subject.setId(UUID.randomUUID());
        subject.setName("Física");
        subject.setColor("#AABBCC");
        subject.setPriority(3);

        LocalDate date = LocalDate.of(2027, 1, 5);
        StudyProjectionDTO dto = ProjectionMapper.toStudyProjectionDTO(
                date, subject, ProjectionMapper.toTopicRef(UUID.randomUUID(), "Cinemática"), 1);

        assertEquals(date, dto.getDate());
        assertEquals("Física", dto.getSubject().getName());
        assertEquals("#AABBCC", dto.getSubjectColor());
        assertEquals(3, dto.getPriority());
        assertEquals("Cinemática", dto.getNextTopic().getName());
        assertEquals(1, dto.getOrder());
    }

    @Test
    void studiedEventDTO_IncludesSummaryAndStudiedTopic() {
        SubjectEntity subject = new SubjectEntity();
        subject.setId(UUID.randomUUID());
        subject.setName("Português");

        TopicEntity topic = new TopicEntity();
        topic.setId(UUID.randomUUID());
        topic.setName("Sintaxe");

        StudySessionEntity session = new StudySessionEntity();
        session.setSubject(subject);
        session.setTopic(topic);
        session.setTotalQuestions(20);
        session.setCorrectQuestions(18);
        session.setActualDuration(45);

        ProjectionEventDTO dto = ProjectionMapper.studiedEventDTO(session, 0);
        assertEquals(ProjectionEventDTO.Status.STUDIED, dto.getStatus());
        assertEquals("Sintaxe", dto.getStudiedTopic().getName());
        assertEquals(20, dto.getSummary().getQuestionsResolved());
        assertEquals(18, dto.getSummary().getCorrectAnswers());
        assertEquals(45, dto.getSummary().getStudyTime());
    }
}
