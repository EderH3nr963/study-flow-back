package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class UserResponseDTO {

    private UUID id;

    private String name;

    private String email;

    private Boolean active;

    private Boolean twoFactorEnabled;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
