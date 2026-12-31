package com.example.demo.controllers;

import com.example.demo.dto.request.StudyConfigRequestDTO;
import com.example.demo.dto.response.StudyConfigResponseDTO;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.StudyConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/study-config")
@Tag(name = "Study Config")
@RequiredArgsConstructor
public class StudyConfigController {

    private final StudyConfigService studyConfigService;

    @GetMapping
    @Operation(summary = "Get user study configuration")
    public ResponseEntity<StudyConfigResponseDTO> getConfig(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(studyConfigService.getStudyConfig(userDetails.getId()));
    }

    @PutMapping
    @Operation(summary = "Update user study configuration")
    public ResponseEntity<StudyConfigResponseDTO> updateConfig(
            @Valid @RequestBody StudyConfigRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(
                studyConfigService.updateStudyConfig(
                        userDetails.getId(),
                        request.getSubjectsPerDay(),
                        request.getReviewsPerDay(),
                        request.getAvailableWeekDays(),
                        request.getWeeklyMockEnabled(),
                        request.getWeeklySimulationDay(),
                        request.getSubjectPriorities()
                )
        );
    }
}
