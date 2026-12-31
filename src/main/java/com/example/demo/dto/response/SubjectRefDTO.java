package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class SubjectRefDTO {
    private UUID id;
    private String name;
}
