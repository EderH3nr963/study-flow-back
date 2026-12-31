package com.example.demo.mapper;

import com.example.demo.dto.request.RegisterRequestDTO;
import com.example.demo.dto.response.AuthResponseDTO;
import com.example.demo.entities.UserEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

public class UserMapper {

    
    public static AuthResponseDTO.UserInfoDTO toUserInfoDTO(UserEntity entity) {
        return AuthResponseDTO.UserInfoDTO.builder()
                .id(entity.getId())
                .name(entity.getName())
                .email(entity.getEmail())
                .build();
    }
    
    public static UserEntity toEntity(RegisterRequestDTO request, PasswordEncoder passwordEncoder) {
        UserEntity user = new UserEntity();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setActive(true);
        return user;
    }
}