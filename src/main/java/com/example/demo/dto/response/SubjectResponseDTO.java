package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.Set;
import java.util.UUID;

@Getter
@Builder
public class SubjectResponseDTO {
    private UUID id;
    private String name;
    private String description;
    private Integer priority;
    private Boolean active;
    private Set<TopicResponseDTO> topics;
    private Integer estimatedDuration;
    private String color;
}