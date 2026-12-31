package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SubjectRequestDTO {
    
    @NotBlank(message = "O nome é obrigatório")
    @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres")
    private String name;

    private String description;

    private Integer estimatedDuration;

    @Pattern(regexp = "^#([A-Fa-f0-9]{6})$", message = "Cor deve ser um código hexadecimal válido (ex: #FF5733)")
    private String color;
}