package com.example.demo.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "study_sessions", indexes = {
        @Index(columnList = "user_id"),
        @Index(columnList = "subject_id")
})
@Getter
@Setter
public class StudySessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id")
    private SubjectEntity subject;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id")
    private TopicEntity topic;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Column(name = "actual_duration")
    private Integer actualDuration;

    @Column(name = "planned_duration")
    private Integer plannedDuration;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_type", nullable = false)
    private SessionType sessionType = SessionType.STUDY;

    @Column(name = "notes")
    private String notes;

    @Column(name = "total_questions")
    private Integer totalQuestions;

    @Column(name = "correct_questions")
    private Integer correctQuestions;

    @Column(name = "incorrect_questions")
    private Integer incorrectQuestions;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum SessionType {
        STUDY, REVIEW, MOCK_EXAM
    }
}
