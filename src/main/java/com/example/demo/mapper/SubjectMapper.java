package com.example.demo.mapper;

import com.example.demo.dto.request.SubjectRequestDTO;
import com.example.demo.dto.request.SubjectPriorityItemDTO;
import com.example.demo.dto.response.SubjectResponseDTO;
import com.example.demo.dto.response.SubjectSummaryDTO;
import com.example.demo.entities.SubjectEntity;
import java.util.stream.Collectors;

public class SubjectMapper {
    

    public static SubjectResponseDTO toResponseDTO(SubjectEntity entity) {
        return SubjectResponseDTO.builder()
                .id(entity.getId())
                .name(entity.getName())
                .description(entity.getDescription())
                .priority(entity.getPriority())
                .active(entity.getActive())
                .topics(entity.getTopics() != null ? entity.getTopics().stream().map(TopicMapper::toResponseDTO).collect(Collectors.toSet()) : null)
                .estimatedDuration(entity.getEstimatedDuration())
                .color(entity.getColor())
                .build();
    }
    
    public static SubjectSummaryDTO toSummaryDTO(SubjectEntity entity) {
        return SubjectSummaryDTO.builder()
                .id(entity.getId())
                .name(entity.getName())
                .priority(entity.getPriority())
                .color(entity.getColor())
                .build();
    }
    
    public static SubjectEntity toEntity(SubjectRequestDTO request) {
        SubjectEntity entity = new SubjectEntity();
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setEstimatedDuration(request.getEstimatedDuration());
        entity.setPriority(2);
        entity.setColor(request.getColor() != null ? request.getColor() : "#000000");
        return entity;
    }
    
    public static void updateEntityFromRequest(SubjectEntity entity, SubjectRequestDTO request) {
        if (request.getName() != null) {
            entity.setName(request.getName());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getEstimatedDuration() != null) {
            entity.setEstimatedDuration(request.getEstimatedDuration());
        }
        if (request.getColor() != null) {
            entity.setColor(request.getColor());
        }
    }
    
    public static SubjectPriorityItemDTO toPriorityItemDTO(SubjectEntity entity) {
        SubjectPriorityItemDTO item = new SubjectPriorityItemDTO();
        item.setId(entity.getId());
        item.setPriority(entity.getPriority());
        return item;
    }
}