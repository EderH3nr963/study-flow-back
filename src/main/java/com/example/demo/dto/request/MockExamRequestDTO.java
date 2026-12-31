package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
public class MockExamRequestDTO {

    @NotBlank(message = "O título é obrigatório")
    @Size(max = 200, message = "O título deve ter no máximo 200 caracteres")
    private String title;

    private String description;

    @NotNull(message = "A data do exame é obrigatória")
    private LocalDate examDate;

    private LocalTime startTime;

    private LocalTime endTime;

    @Size(max = 200, message = "A banca deve ter no máximo 200 caracteres")
    private String board;

    @Size(max = 500, message = "O edital deve ter no máximo 500 caracteres")
    private String notice;

    private String notes;
}