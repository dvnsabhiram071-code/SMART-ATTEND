package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.AuthDtos.*;
import com.kishkinda.smartattend.entity.Enums.AccountAuditAction;
import com.kishkinda.smartattend.entity.Enums.AccountStatus;
import com.kishkinda.smartattend.entity.LoginHistory;
import com.kishkinda.smartattend.entity.PasswordReset;
import com.kishkinda.smartattend.entity.User;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.LoginHistoryRepository;
import com.kishkinda.smartattend.repository.PasswordResetRepository;
import com.kishkinda.smartattend.repository.UserRepository;
import com.kishkinda.smartattend.security.CaptchaVerifier;
import com.kishkinda.smartattend.security.JwtTokenProvider;
import com.kishkinda.smartattend.security.RateLimiterService;
import com.kishkinda.smartattend.security.TemporaryPasswordGenerator;
import com.kishkinda.smartattend.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetRepository passwordResetRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailService emailService;
    private final RateLimiterService rateLimiterService;
    private final CaptchaVerifier captchaVerificationService;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final AdminService adminService;

    public AuthService(
            UserRepository userRepository,
            PasswordResetRepository passwordResetRepository,
            LoginHistoryRepository loginHistoryRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            EmailService emailService,
            RateLimiterService rateLimiterService,
            CaptchaVerifier captchaVerificationService,
            TemporaryPasswordGenerator passwordGenerator,
            AdminService adminService) {
        this.userRepository = userRepository;
        this.passwordResetRepository = passwordResetRepository;
        this.loginHistoryRepository = loginHistoryRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.emailService = emailService;
        this.rateLimiterService = rateLimiterService;
        this.captchaVerificationService = captchaVerificationService;
        this.passwordGenerator = passwordGenerator;
        this.adminService = adminService;
    }

    @Transactional
    public LoginResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        String identifier = request.identifier().trim();
        String normalizedMobile = identifier.replaceAll("\\s+", "");
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : "127.0.0.1";
        String rateKey = "LOGIN:" + clientIp + ":" + identifier.toLowerCase();

        rateLimiterService.checkRateLimit(rateKey, 20, 60,
                "Too many login attempts. Please wait a minute before trying again.");

        captchaVerificationService.verifyToken(request.captchaToken(), clientIp);

        User user = userRepository.findByUserCodeIgnoreCase(identifier)
                .or(() -> userRepository.findByEmailIgnoreCase(identifier))
                .or(() -> userRepository.findByMobileNumber(normalizedMobile))
                .orElse(null);

        if (user == null) {
            recordLoginAttempt(null, identifier, "PORTAL", httpRequest, false, "Account not found");
            throw new AppException(HttpStatus.UNAUTHORIZED, "Invalid credentials. Please check your ID, email, mobile number, and password.");
        }

        // Institution isolation verification
        if (StringUtils.hasText(request.institutionSubdomain()) && StringUtils.hasText(user.getInstitutionSubdomain())) {
            String requestedSub = request.institutionSubdomain().trim().toLowerCase();
            if (!requestedSub.equalsIgnoreCase(user.getInstitutionSubdomain())) {
                recordLoginAttempt(user, identifier, user.getRole().name(), httpRequest, false, "Institution mismatch: " + requestedSub);
                throw new AppException(HttpStatus.UNAUTHORIZED, "Invalid credentials for the selected institution URL.");
            }
        }

        if (user.getStatus() == AccountStatus.INACTIVE || user.getStatus() == AccountStatus.LOCKED) {
            recordLoginAttempt(user, identifier, user.getRole().name(), httpRequest, false, "Account " + user.getStatus());
            throw new AppException(HttpStatus.FORBIDDEN, "Your account is currently " + user.getStatus().name().toLowerCase() + ". Contact your Administrator.");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            recordLoginAttempt(user, identifier, user.getRole().name(), httpRequest, false, "Wrong password");
            throw new AppException(HttpStatus.UNAUTHORIZED, "Invalid credentials. Please check your ID, email, mobile number, and password.");
        }

        if (user.isMustChangePassword() && user.getTempPasswordExpiresAt() != null
                && user.getTempPasswordExpiresAt().isBefore(LocalDateTime.now())) {
            recordLoginAttempt(user, identifier, user.getRole().name(), httpRequest, false, "Temporary password expired");
            throw new AppException(HttpStatus.FORBIDDEN,
                    "Your temporary password has expired after 24 hours. Please contact your Administrator to resend a new temporary password.");
        }

        if (!user.isMustChangePassword() && user.getStatus() != AccountStatus.ACTIVE) {
            recordLoginAttempt(user, identifier, user.getRole().name(), httpRequest, false, "Account pending activation");
            throw new AppException(HttpStatus.FORBIDDEN, "Account is not active. Please contact your Administrator.");
        }

        boolean requiresPasswordChange = user.isMustChangePassword();
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);
        rateLimiterService.reset(rateKey);
        recordLoginAttempt(user, identifier, user.getRole().name(), httpRequest, true,
                requiresPasswordChange ? "Mandatory password change required" : null);

        UserPrincipal principal = new UserPrincipal(user, requiresPasswordChange);
        String token = jwtTokenProvider.generateToken(principal, requiresPasswordChange);
        return new LoginResponse(token, "Bearer", requiresPasswordChange, toUserInfo(user));
    }

    @Transactional
    public LoginResponse completeFirstLoginPasswordChange(Long userId, FirstLoginChangePasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "New password and confirm password do not match");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));

        if (!passwordEncoder.matches(request.temporaryPassword(), user.getPasswordHash())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Temporary password is incorrect");
        }
        if (user.getTempPasswordExpiresAt() != null && user.getTempPasswordExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AppException(HttpStatus.FORBIDDEN,
                    "Your temporary password has expired after 24 hours. Ask your Administrator to resend credentials.");
        }
        if (request.newPassword().equals(request.temporaryPassword())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "New password must be different from your temporary password");
        }

        passwordGenerator.validateNewPasswordStrength(
                request.newPassword(),
                user.getUserCode(),
                user.getFullName(),
                user.getMobileNumber()
        );

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        user.setTempPasswordExpiresAt(null);
        user.setStatus(AccountStatus.ACTIVE);
        user.setLastPasswordChangedAt(LocalDateTime.now());
        userRepository.save(user);

        adminService.recordAccountAudit(
                user,
                AccountAuditAction.FIRST_LOGIN_PASSWORD_CHANGED,
                user.getUserCode(),
                "Mandatory first-login password change completed; account activated",
                user.getEmailDeliveryStatus()
        );

        UserPrincipal fullPrincipal = new UserPrincipal(user, false);
        String fullToken = jwtTokenProvider.generateToken(fullPrincipal, false);
        return new LoginResponse(fullToken, "Bearer", false, toUserInfo(user));
    }

    @Transactional
    public ApiMessageResponse forgotPassword(ForgotPasswordRequest request) {
        String email = request.email().trim();
        rateLimiterService.checkRateLimit("OTP_RST:" + email.toLowerCase(), 10, 300,
                "Too many password reset OTP requests. Please wait a few minutes.");
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "No account found with that email"));

        String otp = generateOtp();
        PasswordReset pr = new PasswordReset();
        pr.setUser(user);
        pr.setEmail(user.getEmail());
        pr.setOtpCode(otp);
        pr.setResetToken(UUID.randomUUID().toString());
        pr.setExpiresAt(LocalDateTime.now().plusMinutes(15));
        pr.setUsed(false);
        passwordResetRepository.save(pr);

        EmailService.EmailDeliveryResult mailResult = emailService.sendPasswordResetOtp(user.getEmail(), user.getFullName(), otp);
        if (!mailResult.delivered()) {
            throw new AppException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to send password reset email: " + mailResult.errorMessage());
        }

        return new ApiMessageResponse(true, "Password reset OTP sent to " + maskEmail(user.getEmail()));
    }

    @Transactional
    public ApiMessageResponse resetPassword(ResetPasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        }

        PasswordReset pr = passwordResetRepository
                .findTopByEmailIgnoreCaseOrderByCreatedAtDesc(request.email().trim())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "No password reset request found"));

        if (pr.isUsed()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "This OTP has already been used");
        }
        if (pr.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Reset OTP has expired");
        }
        if (!pr.getOtpCode().equals(request.otpCode().trim())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Invalid OTP code");
        }

        User user = pr.getUser();
        passwordGenerator.validateNewPasswordStrength(
                request.newPassword(),
                user.getUserCode(),
                user.getFullName(),
                user.getMobileNumber()
        );

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        user.setTempPasswordExpiresAt(null);
        user.setLastPasswordChangedAt(LocalDateTime.now());
        if (user.getStatus() == AccountStatus.PENDING_ACTIVATION) {
            user.setStatus(AccountStatus.ACTIVE);
        }
        userRepository.save(user);

        pr.setUsed(true);
        passwordResetRepository.save(pr);

        return new ApiMessageResponse(true, "Password reset successfully. You may now sign in.");
    }

    @Transactional
    public ApiMessageResponse changePassword(Long userId, ChangePasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "New passwords do not match");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        passwordGenerator.validateNewPasswordStrength(
                request.newPassword(),
                user.getUserCode(),
                user.getFullName(),
                user.getMobileNumber()
        );

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        user.setTempPasswordExpiresAt(null);
        user.setStatus(AccountStatus.ACTIVE);
        user.setLastPasswordChangedAt(LocalDateTime.now());
        userRepository.save(user);
        return new ApiMessageResponse(true, "Password updated successfully");
    }

    @Transactional(readOnly = true)
    public UserInfo getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));
        return toUserInfo(user);
    }

    @Transactional
    public UserInfo updateNotificationPreferences(Long userId, boolean notifyEmail, boolean notifyInApp, String profilePictureUrl) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));
        user.setNotifyEmail(notifyEmail);
        user.setNotifyInApp(notifyInApp);
        if (profilePictureUrl != null) {
            user.setProfilePictureUrl(profilePictureUrl);
        }
        return toUserInfo(userRepository.save(user));
    }

    public UserInfo toUserInfo(User user) {
        return new UserInfo(
                user.getId(),
                user.getUserCode(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getStatus(),
                user.isMustChangePassword(),
                user.getInstitutionSubdomain(),
                user.getProfilePictureUrl(),
                user.isNotifyEmail(),
                user.isNotifyInApp()
        );
    }

    private void recordLoginAttempt(User user, String identifier, String role, HttpServletRequest req, boolean success, String reason) {
        LoginHistory lh = new LoginHistory();
        lh.setUser(user);
        lh.setIdentifierUsed(identifier);
        lh.setRole(role);
        lh.setIpAddress(req != null ? req.getRemoteAddr() : "127.0.0.1");
        lh.setUserAgent(req != null ? req.getHeader("User-Agent") : "unknown");
        lh.setSuccess(success);
        lh.setFailureReason(reason);
        loginHistoryRepository.save(lh);
    }

    private String generateOtp() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    private String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 2) return email;
        return email.substring(0, 2) + "***" + email.substring(at);
    }
}
