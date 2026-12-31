package com.example.demo.mapper;

import com.example.demo.dto.request.StudySessionRequestDTO;
import com.example.demo.dto.response.StudySessionResponseDTO;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;

public class StudySessionMapper {
    
    public static StudySessionResponseDTO toResponseDTO(StudySessionEntity entity) {
        SubjectEntity subject = entity.getSubject();
        TopicEntity topic = entity.getTopic();

        return StudySessionResponseDTO.builder()
                .id(entity.getId())
                .subjectId(subject != null ? subject.getId() : null)
                .subjectName(subject != null ? subject.getName() : null)
                .subjectColor(subject != null ? subject.getColor() : null)
                .topicId(topic != null ? topic.getId() : null)
                .topicName(topic != null ? topic.getName() : null)
                .startedAt(entity.getStartedAt())
                .finishedAt(entity.getFinishedAt())
                .actualDuration(entity.getActualDuration())
                .plannedDuration(entity.getPlannedDuration())
                .totalQuestions(entity.getTotalQuestions())
                .correctQuestions(entity.getCorrectQuestions())
                .incorrectQuestions(entity.getIncorrectQuestions())
                .notes(entity.getNotes())
                .sessionType(entity.getSessionType())
                .createdAt(entity.getCreatedAt())
                .build();
    }
    
    public static void updateEntityFromRequest(StudySessionEntity entity, StudySessionRequestDTO request) {
        if (request.getStartedAt() != null) {
            entity.setStartedAt(request.getStartedAt());
        }
        if (request.getFinishedAt() != null) {
            entity.setFinishedAt(request.getFinishedAt());
        }
        if (request.getActualDuration() != null) {
            entity.setActualDuration(request.getActualDuration());
        }
        if (request.getPlannedDuration() != null) {
            entity.setPlannedDuration(request.getPlannedDuration());
        }
        if (request.getTotalQuestions() != null) {
            entity.setTotalQuestions(request.getTotalQuestions());
        }
        if (request.getCorrectQuestions() != null) {
            entity.setCorrectQuestions(request.getCorrectQuestions());
        }
        if (request.getIncorrectQuestions() != null) {
            entity.setIncorrectQuestions(request.getIncorrectQuestions());
        }
        if (request.getNotes() != null) {
            entity.setNotes(request.getNotes());
        }
        if (request.getSessionType() != null) {
            entity.setSessionType(request.getSessionType());
        }
    }
}