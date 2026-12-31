package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;

@Getter
@Builder
public class StudyConfigResponseDTO {

    private Integer subjectsPerDay;

    private Integer reviewsPerDay;

    private Set<DayOfWeek> availableWeekDays;

    private Boolean weeklyMockEnabled;

    private DayOfWeek weeklySimulationDay;

    private List<SubjectSummaryDTO> subjects;
}