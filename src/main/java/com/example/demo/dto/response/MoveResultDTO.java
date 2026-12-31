package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;
import java.util.List;

@Getter
@Builder
public class MoveResultDTO {
    private TopicResponseDTO moved;
    private List<TopicResponseDTO> sourceScope;
    private List<TopicResponseDTO> targetScope;
}