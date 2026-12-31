package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class AuthSessionResponseDTO {
    private UUID id;
    private String location;
    private LocalDateTime loginAt;
    private String deviceType;
    private String userAgent;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private boolean current;
}
