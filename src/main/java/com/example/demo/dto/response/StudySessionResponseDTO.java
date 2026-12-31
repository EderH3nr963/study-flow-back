package com.example.demo.dto.response;

import com.example.demo.entities.StudySessionEntity;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class StudySessionResponseDTO {

    private UUID id;

    private UUID subjectId;

    private String subjectName;

    private String subjectColor;

    private UUID topicId;

    private String topicName;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private Integer actualDuration;

    private Integer plannedDuration;

    private Integer totalQuestions;

    private Integer correctQuestions;

    private Integer incorrectQuestions;

    private String notes;

    private StudySessionEntity.SessionType sessionType;

    private LocalDateTime createdAt;
}