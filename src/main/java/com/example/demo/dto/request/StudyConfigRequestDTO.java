package com.example.demo.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;

@Getter
@Setter
public class StudyConfigRequestDTO {

    @NotNull(message = "A quantidade de matérias por dia é obrigatória")
    @Min(value = 1, message = "A quantidade de matérias por dia deve ser no mínimo 1")
    private Integer subjectsPerDay;

    @Min(value = 1, message = "A quantidade de revisões por dia deve ser no mínimo 1")
    @Max(value = 5, message = "A quantidade de revisões por dia deve ser no máximo 5")
    private Integer reviewsPerDay;

    private Set<DayOfWeek> availableWeekDays;

    private Boolean weeklyMockEnabled = false;

    private DayOfWeek weeklySimulationDay = null;

    @Valid
    private List<SubjectPriorityItemDTO> subjectPriorities;
}