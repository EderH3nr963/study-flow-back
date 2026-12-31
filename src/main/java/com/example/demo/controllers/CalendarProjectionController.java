package com.example.demo.controllers;

import com.example.demo.dto.response.CalendarProjectionResponseDTO;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.CalendarProjectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/calendar/projection")
@RequiredArgsConstructor
@Tag(name = "Calendar Projection", description = "Endpoints for managing study schedule projection")
public class CalendarProjectionController {

    private final CalendarProjectionService projectionService;

    @GetMapping
    @Operation(summary = "Get study schedule projection", description = "Generates a study projection from the current day to the end of the requested month")
    public ResponseEntity<CalendarProjectionResponseDTO> getProjection(
            @RequestParam int month,
            @RequestParam int year,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        return ResponseEntity.ok(projectionService.projectStudySchedule(userDetails.getId(), month, year));
    }
}