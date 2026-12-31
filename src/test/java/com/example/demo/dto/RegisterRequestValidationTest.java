package com.example.demo.dto;

import com.example.demo.dto.request.RegisterRequestDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegisterRequestValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    void shouldAcceptValidStrongPassword() {
        RegisterRequestDTO request = createValidRequest("Senha@123");

        Set<ConstraintViolation<RegisterRequestDTO>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Ab1!xyz",
            "senha@123",
            "SENHA@123",
            "Senha@abc",
            "Senha1234",
            "Senha 1234",
            "Senha@ 12"
    })
    void shouldRejectInvalidPasswords(String invalidPassword) {
        RegisterRequestDTO request = createValidRequest(invalidPassword);

        Set<ConstraintViolation<RegisterRequestDTO>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> "password".equals(v.getPropertyPath().toString())));
    }

    @Test
    void shouldRejectBlankNameInvalidEmailAndBlankConfirmPassword() {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setName("   ");
        request.setEmail("email-invalido");
        request.setPassword("Senha@123");
        request.setConfirmPassword("");

        Set<ConstraintViolation<RegisterRequestDTO>> violations = validator.validate(request);

        assertTrue(violations.stream().anyMatch(v -> "name".equals(v.getPropertyPath().toString())));
        assertTrue(violations.stream().anyMatch(v -> "email".equals(v.getPropertyPath().toString())));
        assertTrue(violations.stream().anyMatch(v -> "confirmPassword".equals(v.getPropertyPath().toString())));
    }

    private RegisterRequestDTO createValidRequest(String password) {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setName("Usuário Teste");
        request.setEmail("usuario@example.com");
        request.setPassword(password);
        request.setConfirmPassword(password);
        return request;
    }
}
