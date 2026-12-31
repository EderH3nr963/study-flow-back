package com.example.demo.controllers;

import com.example.demo.dto.request.SubjectRequestDTO;
import com.example.demo.dto.response.SubjectResponseDTO;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.SubjectService;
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
@RequestMapping("/api/subjects")
@Tag(name = "Subjects")
@RequiredArgsConstructor
public class SubjectController {

    private final SubjectService subjectService;

    @PostMapping
    @Operation(summary = "Create subject")
    public ResponseEntity<SubjectResponseDTO> create(
            @Valid @RequestBody SubjectRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(subjectService.create(userDetails.getId(), request));
    }

    @GetMapping
    @Operation(summary = "List subjects")
    public ResponseEntity<List<SubjectResponseDTO>> list(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(subjectService.list(userDetails.getId()));
    }
    
    @PutMapping("/{id}")
    @Operation(summary = "Edit subject")
    public ResponseEntity<SubjectResponseDTO> update(
            @PathVariable UUID id,
            @Valid @RequestBody SubjectRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(subjectService.update(userDetails.getId(), id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Archive subject")
    public ResponseEntity<Void> archive(
            @PathVariable UUID id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        subjectService.archive(userDetails.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
