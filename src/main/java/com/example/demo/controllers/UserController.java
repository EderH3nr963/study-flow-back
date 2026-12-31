package com.example.demo.controllers;

import com.example.demo.dto.request.EditEmailRequestDTO;
import com.example.demo.dto.request.EmailVerificationDTO;
import com.example.demo.dto.request.EditNameRequestDTO;
import com.example.demo.dto.request.EditPasswordRequestDTO;
import com.example.demo.dto.request.TwoFactorDisableVerifyDTO;
import com.example.demo.dto.response.UserResponseDTO;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.RateLimitService;
import com.example.demo.services.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "User")
public class UserController {

    private final UserService userService;
    private final RateLimitService rateLimitService;

    @GetMapping("/me")
    public ResponseEntity<UserResponseDTO> me(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(userService.getCurrentUser(userDetails.getId()));
    }

    @PostMapping("/request-email-change")
    public ResponseEntity<Void> requestEmailChange(
            @Valid @RequestBody EditEmailRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            HttpServletRequest httpRequest) {
        rateLimitService.checkEmailChangeRequest(httpRequest, userDetails.getId());
        userService.requestEmailChange(userDetails.getId(), request);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/request-email-change/verify")
    public ResponseEntity<Void> verifyEmailCode(
            @Valid @RequestBody EmailVerificationDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        userService.verifyEmailCode(userDetails.getId(), request);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/name")
    public ResponseEntity<Void> updateName(
            @Valid @RequestBody EditNameRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        userService.updateName(userDetails.getId(), request);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/password")
    public ResponseEntity<Void> updatePassword(
            @Valid @RequestBody EditPasswordRequestDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        userService.updatePassword(userDetails.getId(), request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/2fa/enable")
    public ResponseEntity<Void> enableTwoFactor(@AuthenticationPrincipal CustomUserDetails userDetails) {
        userService.enableTwoFactor(userDetails.getId());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/2fa/disable/request")
    public ResponseEntity<Void> requestDisableTwoFactor(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            HttpServletRequest httpRequest) {
        rateLimitService.checkTwoFactorDisableRequest(httpRequest, userDetails.getId());
        userService.requestDisableTwoFactor(userDetails.getId());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/2fa/disable/verify")
    public ResponseEntity<Void> verifyDisableTwoFactor(
            @Valid @RequestBody TwoFactorDisableVerifyDTO request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        userService.verifyDisableTwoFactor(userDetails.getId(), request);
        return ResponseEntity.ok().build();
    }
}