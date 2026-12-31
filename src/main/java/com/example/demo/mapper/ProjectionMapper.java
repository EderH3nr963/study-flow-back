package com.example.demo.mapper;

import com.example.demo.dto.response.*;
import com.example.demo.entities.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ProjectionMapper {

    public static SubjectRefDTO toSubjectRef(SubjectEntity subject) {
        if (subject == null) {
            return null;
        }
        return SubjectRefDTO.builder()
                .id(subject.getId())
                .name(subject.getName())
                .build();
    }

    public static TopicRefDTO toTopicRef(TopicEntity topic) {
        if (topic == null) {
            return null;
        }
        return toTopicRef(topic.getId(), topic.getName());
    }

    public static TopicRefDTO toTopicRef(UUID id, String name) {
        if (id == null) {
            return null;
        }
        return TopicRefDTO.builder()
                .id(id)
                .name(name)
                .build();
    }

    public static StudyProjectionDTO toStudyProjectionDTO(LocalDate date, SubjectEntity subject,
                                                          TopicRefDTO nextTopic, int order) {
        return StudyProjectionDTO.builder()
                .date(date)
                .subject(toSubjectRef(subject))
                .subjectColor(subject.getColor())
                .priority(subject.getPriority())
                .nextTopic(nextTopic)
                .order(order)
                .build();
    }

    public static ReviewCalendarDTO toReviewCalendarDTO(ReviewEntity review) {
        return toReviewCalendarDTO(review, review.getScheduledDate());
    }

    public static ReviewCalendarDTO toReviewCalendarDTO(ReviewEntity review, LocalDate displayDate) {
        TopicEntity topic = review.getTopic();
        SubjectEntity subject = topic != null ? topic.getSubject() : null;
        return ReviewCalendarDTO.builder()
                .id(review.getId())
                .date(review.getCompletedAt() != null ? review.getCompletedAt().toLocalDate() : displayDate)
                .scheduledDate(review.getScheduledDate())
                .reviewLevel(review.getReviewLevel())
                .status(review.getStatus().name())
                .performance(review.getPerformance() != null ? review.getPerformance().name() : null)
                .completedAt(review.getCompletedAt())
                .subject(toSubjectRef(subject))
                .subjectColor(subject != null ? subject.getColor() : null)
                .topic(toTopicRef(topic))
                .execution(toExecutionSummary(review.getStudySession()))
                .build();
    }

    public static MockExamCalendarDTO toMockExamCalendarDTO(MockExamEntity mockExam) {
        StudySessionEntity session = mockExam.getStudySession();
        return MockExamCalendarDTO.builder()
                .id(mockExam.getId())
                .date(mockExam.getExamDate())
                .examDate(mockExam.getExamDate())
                .startTime(mockExam.getStartTime())
                .endTime(mockExam.getEndTime())
                .board(mockExam.getBoard())
                .status(mockExam.getStatus())
                .execution(toExecutionSummary(session))
                .build();
    }

    private static ExecutionSummaryDTO toExecutionSummary(StudySessionEntity session) {
        if (session == null) {
            return null;
        }
        return ExecutionSummaryDTO.builder()
                .sessionId(session.getId())
                .startedAt(session.getStartedAt())
                .finishedAt(session.getFinishedAt())
                .actualDuration(session.getActualDuration())
                .plannedDuration(session.getPlannedDuration())
                .totalQuestions(session.getTotalQuestions())
                .correctQuestions(session.getCorrectQuestions())
                .incorrectQuestions(session.getIncorrectQuestions())
                .notes(session.getNotes())
                .build();
    }

    public static ProjectionSummaryDTO toSummaryDTO(StudySessionEntity session) {
        return ProjectionSummaryDTO.builder()
                .questionsResolved(session.getTotalQuestions())
                .correctAnswers(session.getCorrectQuestions())
                .studyTime(session.getActualDuration())
                .build();
    }

    public static List<ProjectionEventDTO> toEventsDTO(
            List<SubjectEntity> chosen,
            Map<UUID, TopicRefDTO> nextTopics) {

        List<ProjectionEventDTO> events = new ArrayList<>();
        for (int i = 0; i < chosen.size(); i++) {
            SubjectEntity subject = chosen.get(i);
            TopicRefDTO nextTopic = nextTopics != null ? nextTopics.get(subject.getId()) : null;
            ProjectionEventDTO event = ProjectionEventDTO.builder()
                    .type(ProjectionEventDTO.Type.STUDY)
                    .subject(toSubjectRef(subject))
                    .subjectColor(subject.getColor())
                    .priority(subject.getPriority())
                    .order(i)
                    .nextTopic(nextTopic)
                    .status(ProjectionEventDTO.Status.PENDING)
                    .build();

            events.add(event);
        }
        return events;
    }

    public static ProjectionEventDTO studiedEventDTO(StudySessionEntity session, int order) {
        SubjectEntity subject = session.getSubject();
        return ProjectionEventDTO.builder()
                .type(ProjectionEventDTO.Type.STUDY)
                .subject(toSubjectRef(subject))
                .subjectColor(subject != null ? subject.getColor() : null)
                .priority(subject != null ? subject.getPriority() : null)
                .order(order)
                .studiedTopic(toTopicRef(session.getTopic()))
                .status(ProjectionEventDTO.Status.STUDIED)
                .summary(toSummaryDTO(session))
                .build();
    }

    public static ProjectionEventDTO reviewEventDTO(ReviewEntity review, int order) {
        TopicEntity topic = review.getTopic();
        SubjectEntity subject = topic != null ? topic.getSubject() : null;
        return ProjectionEventDTO.builder()
                .type(ProjectionEventDTO.Type.REVIEW)
                .subject(toSubjectRef(subject))
                .subjectColor(subject != null ? subject.getColor() : null)
                .priority(subject != null ? subject.getPriority() : null)
                .order(order)
                .nextTopic(toTopicRef(topic.getId(), topic.getName()))
                .status(ProjectionEventDTO.Status.PENDING)
                .build();
    }

    public static ProjectionEventDTO mockExamEventDTO() {
        return ProjectionEventDTO.builder()
                .type(ProjectionEventDTO.Type.MOCK_EXAM)
                .order(0)
                .build();
    }
}