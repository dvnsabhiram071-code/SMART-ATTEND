package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AuthDtos.*;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(authService.login(request, httpRequest));
    }

    @PostMapping("/first-login/change-password")
    public ResponseEntity<LoginResponse> completeFirstLoginPasswordChange(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody FirstLoginChangePasswordRequest request) {
        return ResponseEntity.ok(authService.completeFirstLoginPasswordChange(principal.getId(), request));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiMessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.ok(authService.forgotPassword(request));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiMessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return ResponseEntity.ok(authService.resetPassword(request));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiMessageResponse> changePassword(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        return ResponseEntity.ok(authService.changePassword(principal.getId(), request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserInfo> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal.getId()));
    }

    @PutMapping("/preferences")
    public ResponseEntity<UserInfo> updatePreferences(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body) {
        boolean notifyEmail = Boolean.parseBoolean(String.valueOf(body.getOrDefault("notifyEmail", true)));
        boolean notifyInApp = Boolean.parseBoolean(String.valueOf(body.getOrDefault("notifyInApp", true)));
        String pic = body.get("profilePictureUrl") != null ? String.valueOf(body.get("profilePictureUrl")) : null;
        return ResponseEntity.ok(authService.updateNotificationPreferences(principal.getId(), notifyEmail, notifyInApp, pic));
    }
}
