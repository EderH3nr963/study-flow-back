package com.example.demo.controllers;

import com.example.demo.dto.response.AuthResponseDTO;
import com.example.demo.dto.response.AuthSessionResponseDTO;
import com.example.demo.dto.request.ForgotPasswordRequestDTO;
import com.example.demo.dto.request.LoginRequestDTO;
import com.example.demo.dto.request.ResetPasswordRequestDTO;
import com.example.demo.dto.request.TwoFactorRequestDTO;
import com.example.demo.dto.request.RegisterRequestDTO;
import com.example.demo.dto.request.VerifyRegistrationRequestDTO;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.services.AuthService;
import com.example.demo.services.RateLimitService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RateLimitService rateLimitService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void register(@Valid @RequestBody RegisterRequestDTO request, HttpServletRequest httpRequest) {
        rateLimitService.checkAuthRegister(httpRequest, request.getEmail());
        authService.register(request);
    }

    @PostMapping("/register/verify")
    @ResponseStatus(HttpStatus.CREATED)
    public void verifyRegistration(
            @Valid @RequestBody VerifyRegistrationRequestDTO request,
            HttpServletRequest httpRequest) {
        rateLimitService.checkAuthRegisterVerify(httpRequest, request.getEmail());
        authService.verifyRegistration(request);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO request,
            HttpServletRequest httpRequest,
            HttpServletResponse response) {
        rateLimitService.checkAuthLogin(httpRequest, request.getEmail());
        return ResponseEntity.ok(authService.login(request, httpRequest, response));
    }

    @PostMapping("/login/2fa")
    public ResponseEntity<AuthResponseDTO> verifyTwoFactor(
            @Valid @RequestBody TwoFactorRequestDTO request,
            HttpServletRequest httpRequest,
            HttpServletResponse response) {
        rateLimitService.checkAuthTwoFactor(httpRequest, request.getEmail());
        return ResponseEntity.ok(authService.verifyTwoFactor(request, httpRequest, response));
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<AuthSessionResponseDTO>> getSessions(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            HttpServletRequest request) {
        return ResponseEntity.ok(authService.getUserSessions(userDetails.getId(), request));
    }

    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<AuthSessionResponseDTO> getSessionById(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            HttpServletRequest request) {
        return ResponseEntity.ok(authService.getUserSession(userDetails.getId(), sessionId, request));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> revokeSession(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            HttpServletRequest request,
            HttpServletResponse response) {
        authService.revokeSession(userDetails.getId(), sessionId, request, response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/refresh")
    public ResponseEntity<Void> refresh(HttpServletRequest request, HttpServletResponse response) {
        authService.refresh(request, response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        authService.logout(request, response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal CustomUserDetails userDetails, HttpServletResponse response) {
        authService.logoutAll(userDetails.getId(), response);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/verify-token")
    public ResponseEntity<Void> verifyToken() {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(
            @Valid @RequestBody ForgotPasswordRequestDTO request,
            HttpServletRequest httpRequest) {
        rateLimitService.checkForgotPassword(httpRequest, request.getEmail());
        authService.requestPasswordReset(request);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(
            @Valid @RequestBody ResetPasswordRequestDTO request,
            HttpServletRequest httpRequest) {
        rateLimitService.checkResetPassword(httpRequest);
        authService.resetPassword(request);
        return ResponseEntity.noContent().build();
    }
}
