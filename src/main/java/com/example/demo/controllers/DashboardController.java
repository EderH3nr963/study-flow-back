package com.example.demo.controllers;

import com.example.demo.dto.response.*;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.CalendarProjectionService;
import com.example.demo.services.StudySessionService;
import com.example.demo.services.SubjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard", description = "Endpoints for dashboard data aggregation")
@RequiredArgsConstructor
public class DashboardController {

    private final SubjectService subjectService;
    private final StudySessionService studySessionService;
    private final CalendarProjectionService calendarProjectionService;

    @Value("${app.timezone:America/Sao_Paulo}")
    private String timezone = "America/Sao_Paulo";

    @GetMapping
    @Operation(summary = "Get dashboard summary data", description = "Returns all data needed for the dashboard in a single request")
    public ResponseEntity<DashboardResponseDTO> getDashboardSummary(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(name = "month", required = false) Integer month,
            @RequestParam(name = "year", required = false) Integer year) {

        LocalDate now = LocalDate.now(ZoneId.of(timezone));
        int targetMonth = month != null ? month : now.getMonthValue();
        int targetYear = year != null ? year : now.getYear();

        List<SubjectResponseDTO> subjects = subjectService.list(userDetails.getId());

        List<StudySessionResponseDTO> sessions = studySessionService.list(userDetails.getId());

        CalendarProjectionResponseDTO calendarProjection = calendarProjectionService.projectStudySchedule(
                userDetails.getId(), targetMonth, targetYear);

        // Build dashboard response
        DashboardResponseDTO response = DashboardResponseDTO.builder()
                .subjects(subjects)
                .sessions(sessions)
                .calendarProjection(calendarProjection)
                .build();

        return ResponseEntity.ok(response);
    }
}