package com.example.demo.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "reviews", indexes = {
        @Index(columnList = "user_id"),
        @Index(columnList = "topic_id"),
        @Index(columnList = "study_session_id")
})
@Getter
@Setter
public class ReviewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id", nullable = false)
    private TopicEntity topic;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "original_study_session_id")
    private StudySessionEntity originalStudySession;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_session_id", unique = true)
    private StudySessionEntity studySession;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "review_level", nullable = false)
    private Integer reviewLevel = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "performance")
    private Performance performance;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ReviewStatus status = ReviewStatus.PENDING;

    @Column(name = "notes")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum Performance {
        VERY_EASY, EASY, MEDIUM, HARD, FORGOT
    }

    public enum ReviewStatus {
        PENDING, COMPLETED, OVERDUE, CANCELED
    }
}
