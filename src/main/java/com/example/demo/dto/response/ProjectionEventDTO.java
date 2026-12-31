package com.example.demo.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class ProjectionEventDTO {

    private Type type;

    private SubjectRefDTO subject;

    private String subjectColor;

    private Integer priority;

    private Integer order;

    private TopicRefDTO nextTopic;

    private TopicRefDTO studiedTopic;

    private Status status;

    private ProjectionSummaryDTO summary;

    public enum Type {
        STUDY,
        MOCK_EXAM,
        REVIEW
    }

    public enum Status {
        PENDING,
        STUDIED
    }
}