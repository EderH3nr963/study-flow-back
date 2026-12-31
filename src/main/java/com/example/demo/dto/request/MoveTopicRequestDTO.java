package com.example.demo.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MoveTopicRequestDTO {

    @Min(value = 1, message = "A posição deve ser maior ou igual a 1")
    @JsonProperty("targetPosition")
    private Integer targetPosition;
}