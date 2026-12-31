package com.example.demo.controllers;

import com.example.demo.dto.request.ReviewCompletionRequestDTO;
import com.example.demo.entities.ReviewEntity;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.ReviewService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/reviews")
@Tag(name = "Reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PatchMapping("/{id}/complete")
    public ResponseEntity<Void> completeReview(
            @PathVariable UUID id,
            @Valid @RequestBody ReviewCompletionRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        reviewService.processReviewPerformance(userDetails.getId(), id, request);
        return ResponseEntity.noContent().build();
    }
}
