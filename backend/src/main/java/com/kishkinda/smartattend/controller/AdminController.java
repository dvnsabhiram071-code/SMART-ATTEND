package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AnalyticsDtos.AdminDashboardDto;
import com.kishkinda.smartattend.dto.AnalyticsDtos.LowAttendanceStudentDto;
import com.kishkinda.smartattend.dto.OperationsDtos.*;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.AdminService;
import com.kishkinda.smartattend.service.AttendanceService;
import com.kishkinda.smartattend.service.DashboardService;
import com.kishkinda.smartattend.service.EmailService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final DashboardService dashboardService;
    private final AdminService adminService;
    private final AttendanceService attendanceService;
    private final EmailService emailService;

    public AdminController(
            DashboardService dashboardService,
            AdminService adminService,
            AttendanceService attendanceService,
            EmailService emailService) {
        this.dashboardService = dashboardService;
        this.adminService = adminService;
        this.attendanceService = attendanceService;
        this.emailService = emailService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardDto> dashboard(@RequestParam(required = false) Long academicYearId) {
        return ResponseEntity.ok(dashboardService.getAdminDashboard(academicYearId));
    }

    @GetMapping("/low-attendance")
    public ResponseEntity<List<LowAttendanceStudentDto>> lowAttendance(
            @RequestParam(required = false) Double threshold,
            @RequestParam(required = false) Long departmentId) {
        return ResponseEntity.ok(attendanceService.getLowAttendanceStudents(threshold, departmentId));
    }

    @PostMapping("/low-attendance/notify")
    public ResponseEntity<Map<String, Object>> notifyLowAttendance(
            @RequestParam(required = false) Double threshold,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(attendanceService.sendLowAttendanceAlerts(threshold, principal));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<List<AttendanceAuditDto>> attendanceAudits() {
        return ResponseEntity.ok(attendanceService.getAuditHistory());
    }

    @GetMapping("/login-history")
    public ResponseEntity<List<LoginHistoryDto>> loginHistory() {
        return ResponseEntity.ok(adminService.getLoginHistory());
    }

    @GetMapping("/account-audits")
    public ResponseEntity<List<AccountAuditDto>> accountAudits() {
        return ResponseEntity.ok(adminService.getAccountAuditLogs());
    }

    @GetMapping("/attendance/corrections")
    public ResponseEntity<List<CorrectionRequestDto>> correctionRequests() {
        return ResponseEntity.ok(attendanceService.getCorrectionRequests());
    }

    @PutMapping("/attendance/corrections/{id}")
    public ResponseEntity<CorrectionRequestDto> reviewCorrection(
            @PathVariable Long id,
            @Valid @RequestBody ReviewCorrectionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(attendanceService.reviewCorrectionRequest(id, request, principal));
    }

    @GetMapping("/settings")
    public ResponseEntity<List<SystemSettingDto>> getSettings() {
        return ResponseEntity.ok(adminService.getAllSettings());
    }

    @PutMapping("/settings")
    public ResponseEntity<List<SystemSettingDto>> updateSettings(
            @Valid @RequestBody UpdateSettingsRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(adminService.updateSettings(request.settings(), principal));
    }

    @GetMapping("/backup")
    public ResponseEntity<Map<String, Object>> backupSummary() {
        return ResponseEntity.ok(adminService.generateBackupSummary());
    }

    @PostMapping("/test-email")
    public ResponseEntity<TestEmailResponse> testEmail(
            @Valid @RequestBody TestEmailRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String recipient = request.recipientEmail().trim();
        EmailService.EmailDeliveryResult result = emailService.sendTestEmail(recipient, principal.getUserCode());
        TestEmailResponse body = new TestEmailResponse(
                result.delivered(),
                recipient,
                "SMART ATTEND Email Configuration Test",
                result.delivered()
                        ? "Test email delivered successfully to " + recipient
                        : "Email delivery failed: " + result.errorMessage(),
                result.errorMessage(),
                LocalDateTime.now()
        );
        return ResponseEntity.status(result.delivered() ? HttpStatus.OK : HttpStatus.BAD_GATEWAY).body(body);
    }
}
