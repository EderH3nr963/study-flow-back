package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ProjectionSummaryDTO {

    private Integer questionsResolved;

    private Integer studyTime;

    private Integer correctAnswers;
}