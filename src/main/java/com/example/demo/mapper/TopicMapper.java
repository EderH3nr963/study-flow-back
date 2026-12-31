package com.example.demo.mapper;

import com.example.demo.dto.request.TopicRequestDTO;
import com.example.demo.dto.response.TopicResponseDTO;
import com.example.demo.entities.TopicEntity;

public class TopicMapper {

    public static TopicResponseDTO toResponseDTO(TopicEntity entity) {
        if (entity == null) return null;

        return TopicResponseDTO.builder()
                .id(entity.getId())
                .subjectId(entity.getSubject() != null ? entity.getSubject().getId() : null)
                .name(entity.getName())
                .description(entity.getDescription())
                .order(entity.getOrder())
                .priority(entity.getPriority())
                .active(entity.getActive())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    public static TopicEntity toEntity(TopicRequestDTO request) {
        TopicEntity entity = new TopicEntity();
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPriority(request.getPriority());
        entity.setActive(true);
        return entity;
    }
}