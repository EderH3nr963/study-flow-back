package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EditNameRequestDTO {

    @NotBlank(message = "O novo nome é obrigatório")
    private String name;
}