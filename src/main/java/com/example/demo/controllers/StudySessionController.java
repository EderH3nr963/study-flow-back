package com.example.demo.controllers;

import com.example.demo.dto.request.StudySessionRequestDTO;
import com.example.demo.dto.response.StudySessionResponseDTO;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.StudySessionService;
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
@RequestMapping("/api/study-sessions")
@Tag(name = "Study Sessions", description = "Endpoints for managing study sessions")
@RequiredArgsConstructor
public class StudySessionController {

    private final StudySessionService studySessionService;

    @PostMapping
    @Operation(summary = "Register a study session")
    public ResponseEntity<StudySessionResponseDTO> create(
            @Valid @RequestBody StudySessionRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(studySessionService.create(userDetails.getId(), request));
    }

    @GetMapping
    @Operation(summary = "List the user's study sessions")
    public ResponseEntity<List<StudySessionResponseDTO>> list(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(studySessionService.list(userDetails.getId()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a study session by id")
    public ResponseEntity<StudySessionResponseDTO> getById(
            @PathVariable UUID id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(studySessionService.getById(userDetails.getId(), id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit a study session")
    public ResponseEntity<StudySessionResponseDTO> update(
            @PathVariable UUID id,
            @Valid @RequestBody StudySessionRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(studySessionService.update(userDetails.getId(), id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a study session")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        studySessionService.delete(userDetails.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
