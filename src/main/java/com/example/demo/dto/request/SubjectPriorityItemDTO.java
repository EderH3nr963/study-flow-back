package com.example.demo.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class SubjectPriorityItemDTO {

    @NotNull(message = "O ID da matéria é obrigatório")
    private UUID id;

    @NotNull(message = "A prioridade é obrigatória")
    @Min(value = 1, message = "A prioridade deve ser um valor entre 1 e 3")
    @Max(value = 3, message = "A prioridade deve ser um valor entre 1 e 3")
    private Integer priority;
}