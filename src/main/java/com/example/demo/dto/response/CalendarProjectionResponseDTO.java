package com.example.demo.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Getter
@Builder
public class CalendarProjectionResponseDTO {

    @JsonProperty("studyProjections")
    private List<StudyProjectionDTO> studyProjections;

    @JsonProperty("reviews")
    private List<ReviewCalendarDTO> reviews;

    @JsonProperty("studySessions")
    private Map<LocalDate, List<StudySessionResponseDTO>> studySessions;

    @JsonProperty("mockExams")
    private List<MockExamCalendarDTO> mockExams;

    @JsonProperty("completedMockExams")
    private List<MockExamCalendarDTO> completedMockExams;
}