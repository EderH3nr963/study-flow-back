package com.example.demo.controllers;

import com.example.demo.dto.response.MoveResultDTO;
import com.example.demo.dto.request.MoveTopicRequestDTO;
import com.example.demo.dto.request.TopicRequestDTO;
import com.example.demo.dto.response.TopicResponseDTO;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.TopicService;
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
@RequestMapping("/api/topics")
@Tag(name = "Topics")
@RequiredArgsConstructor
public class TopicController {

    private final TopicService topicService;

    @PostMapping
    @Operation(summary = "Create topic")
    public ResponseEntity<TopicResponseDTO> create(
            @Valid @RequestBody TopicRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(topicService.create(userDetails.getId(), request.getSubjectId(), request));
    }

    @GetMapping("/subject/{subjectId}")
    @Operation(summary = "List root topics of a subject")
    public ResponseEntity<List<TopicResponseDTO>> listRoots(
            @PathVariable UUID subjectId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(topicService.listRootsBySubject(userDetails.getId(), subjectId));
    }

    @GetMapping("/subject/{subjectId}/tree")
    @Operation(summary = "List the full topic hierarchy of a subject")
    public ResponseEntity<List<TopicResponseDTO>> listTree(
            @PathVariable UUID subjectId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(topicService.listTreeBySubject(userDetails.getId(), subjectId));
    }

    @PatchMapping("/{topicId}/move")
    @Operation(summary = "Move or reorder a topic within its subject")
    public ResponseEntity<MoveResultDTO> move(
            @PathVariable UUID topicId,
            @Valid @RequestBody MoveTopicRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(topicService.move(
                userDetails.getId(), topicId, request.getTargetPosition()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit topic")
    public ResponseEntity<TopicResponseDTO> update(
            @PathVariable UUID id,
            @Valid @RequestBody TopicRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(topicService.update(userDetails.getId(), id, request.getName(), request.getDescription()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete topic")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        topicService.delete(userDetails.getId(), id);
        return ResponseEntity.noContent().build();
    }
}