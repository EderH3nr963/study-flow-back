package com.example.demo.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

/**
 * Projeção dinâmica de um estudo normal. Não representa uma execução real
 * e não é persistida no banco de dados.
 */
@Getter
@Builder
public class StudyProjectionDTO {

    private LocalDate date;

    private SubjectRefDTO subject;

    private String subjectColor;

    private Integer priority;

    private TopicRefDTO nextTopic;

    private Integer order;
}