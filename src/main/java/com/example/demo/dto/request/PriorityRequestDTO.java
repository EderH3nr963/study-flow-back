package com.example.demo.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PriorityRequestDTO {

    @NotNull(message = "A prioridade é obrigatória")
    private Integer priority;
}