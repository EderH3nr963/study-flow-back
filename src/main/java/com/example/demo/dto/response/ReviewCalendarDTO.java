package com.example.demo.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Revisão representada no calendário. Contém dados de agendamento (ReviewEntity)
 * e, quando concluída, um resumo da execução vinculada (StudySessionEntity).
 */
@Getter
@Builder
public class ReviewCalendarDTO {

    private UUID id;

    private LocalDate date;

    private LocalDate scheduledDate;

    private Integer reviewLevel;

    private String status;

    private String performance;

    private LocalDateTime completedAt;

    private SubjectRefDTO subject;

    private String subjectColor;

    private TopicRefDTO topic;

    private ExecutionSummaryDTO execution;
}