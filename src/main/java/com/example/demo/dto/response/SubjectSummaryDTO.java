package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class SubjectSummaryDTO {

    private UUID id;

    private String name;

    private Integer priority;

    private String color;
}