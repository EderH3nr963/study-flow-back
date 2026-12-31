package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class TopicResponseDTO {
    private UUID id;
    private UUID subjectId;
    private String name;
    private String description;
    private Integer order;
    private Integer priority;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}