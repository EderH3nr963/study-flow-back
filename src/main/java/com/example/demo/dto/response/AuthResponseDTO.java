package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class AuthResponseDTO {
    private String tokenType;
    private Long expiresIn;
    private UserInfoDTO userInfo;
    private Boolean twoFactorRequired;

    @Getter
    @Builder
    public static class UserInfoDTO {
        private UUID id;
        private String name;
        private String email;
    }
}