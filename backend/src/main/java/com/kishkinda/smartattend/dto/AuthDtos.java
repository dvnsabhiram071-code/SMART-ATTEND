package com.kishkinda.smartattend.dto;

import com.kishkinda.smartattend.entity.Enums.AccountStatus;
import com.kishkinda.smartattend.entity.Enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank(message = "Registration ID, Email, or Phone Number is required") String identifier,
            @NotBlank(message = "Password is required") String password,
            String captchaToken,
            String institutionSubdomain
    ) {}

    public record UserInfo(
            Long id,
            String userCode,
            String email,
            String fullName,
            Role role,
            AccountStatus status,
            boolean mustChangePassword,
            String institutionSubdomain,
            String profilePictureUrl,
            boolean notifyEmail,
            boolean notifyInApp
    ) {}

    public record LoginResponse(
            String token,
            String tokenType,
            boolean requiresPasswordChange,
            UserInfo user
    ) {}

    public record FirstLoginChangePasswordRequest(
            @NotBlank(message = "Temporary password is required") String temporaryPassword,
            @NotBlank(message = "New password is required") @Size(min = 8, message = "New password must be at least 8 characters") String newPassword,
            @NotBlank(message = "Confirm password is required") String confirmPassword
    ) {}

    public record ForgotPasswordRequest(
            @NotBlank(message = "Email is required") @Email String email
    ) {}

    public record ResetPasswordRequest(
            @NotBlank(message = "Email is required") @Email String email,
            @NotBlank(message = "OTP code is required") String otpCode,
            @NotBlank(message = "New password is required") @Size(min = 8, message = "Password must be at least 8 characters") String newPassword,
            @NotBlank(message = "Confirm password is required") String confirmPassword
    ) {}

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required") String currentPassword,
            @NotBlank(message = "New password is required") @Size(min = 8, message = "Password must be at least 8 characters") String newPassword,
            @NotBlank(message = "Confirm password is required") String confirmPassword
    ) {}

    public record ApiMessageResponse(boolean success, String message, Object data) {
        public ApiMessageResponse(boolean success, String message) {
            this(success, message, null);
        }
    }
}
