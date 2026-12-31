package com.example.demo.controllers;

import com.example.demo.dto.request.MockExamCompletionRequestDTO;
import com.example.demo.dto.request.MockExamRequestDTO;
import com.example.demo.dto.response.MockExamCalendarDTO;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.MockExamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/mock-exams")
@RequiredArgsConstructor
@Tag(name = "Mock Exams", description = "Endpoints for managing mock exams")
public class MockExamController {

    private final MockExamService mockExamService;

    @PostMapping
    @Operation(summary = "Agendar um novo simulado", description = "Cria um novo simulado com data e características definidas")
    public ResponseEntity<MockExamCalendarDTO> schedule(
            @Valid @RequestBody MockExamRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        MockExamCalendarDTO scheduled = mockExamService.schedule(userDetails.getId(), request);
        return ResponseEntity.ok(scheduled);
    }

    @PatchMapping("/{id}/complete")
    @Operation(summary = "Finalizar um simulado", description = "Registra a conclusão de um simulado com desempenho")
    public ResponseEntity<MockExamCalendarDTO> complete(
            @PathVariable UUID id,
            @Valid @RequestBody MockExamCompletionRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        MockExamCalendarDTO completed = mockExamService.complete(userDetails.getId(), id, request);
        return ResponseEntity.ok(completed);
    }

    @GetMapping
    @Operation(summary = "Listar simulados do usuário", description = "Retorna a lista de simulados cadastrados para o usuário")
    public ResponseEntity<List<MockExamCalendarDTO>> list(
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        List<MockExamCalendarDTO> mockExams = mockExamService.list(userDetails.getId());
        return ResponseEntity.ok(mockExams);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obter um simulado por ID", description = "Retorna os detalhes de um simulado específico")
    public ResponseEntity<MockExamCalendarDTO> getById(
            @PathVariable UUID id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        MockExamCalendarDTO mockExam = mockExamService.getById(userDetails.getId(), id);
        return ResponseEntity.ok(mockExam);
    }
}