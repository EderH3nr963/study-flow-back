package com.example.demo.repositories.projection;

public record SubjectNextTopicProjection(
    String getSubjectId,
    String getSubjectName,
    String getSubjectColor,
    Integer getSubjectPriority,
    String getTopicId,
    String getTopicName
) {
}
