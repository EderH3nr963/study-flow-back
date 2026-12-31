package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Simulado representado no calendário. Contém dados de agendamento (MockExamEntity)
 * e, quando executado, um resumo da execução vinculada (StudySessionEntity).
 */
@Getter
@Builder
public class MockExamCalendarDTO {

    private UUID id;

    private LocalDate date;

    private LocalDate examDate;

    private LocalTime startTime;

    private LocalTime endTime;

    private String board;

    private String status;

    private ExecutionSummaryDTO execution;
}