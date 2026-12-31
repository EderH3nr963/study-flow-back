package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Resumo da execução real de uma atividade, obtido a partir de StudySessionEntity.
 * Usado por revisões e simulados concluídos para não duplicar métricas de execução.
 */
@Getter
@Builder
public class ExecutionSummaryDTO {

    private UUID sessionId;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private Integer actualDuration;

    private Integer plannedDuration;

    private Integer totalQuestions;

    private Integer correctQuestions;

    private Integer incorrectQuestions;

    private String notes;
}