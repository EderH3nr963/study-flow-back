package com.example.demo.dto.request;

import com.example.demo.entities.StudySessionEntity;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class StudySessionRequestDTO {

    private UUID subjectId;

    private UUID topicId;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    @Min(value = 0, message = "A duração real não pode ser negativa")
    private Integer actualDuration;

    @Min(value = 0, message = "A duração planejada não pode ser negativa")
    private Integer plannedDuration;

    @Min(value = 0, message = "O total de questões não pode ser negativo")
    private Integer totalQuestions;

    @Min(value = 0, message = "A quantidade de questões corretas não pode ser negativa")
    private Integer correctQuestions;

    @Min(value = 0, message = "A quantidade de questões incorretas não pode ser negativa")
    private Integer incorrectQuestions;

    private String notes;

    private StudySessionEntity.SessionType sessionType;
}