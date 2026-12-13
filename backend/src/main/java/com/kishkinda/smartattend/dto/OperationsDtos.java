package com.kishkinda.smartattend.dto;

import com.kishkinda.smartattend.entity.Enums.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public final class OperationsDtos {
    private OperationsDtos() {}

    public record TimetableDto(
            Long id,
            Long departmentId,
            String departmentCode,
            Long semesterId,
            Integer semesterNumber,
            Long sectionId,
            String sectionName,
            Long subjectId,
            String subjectCode,
            String subjectName,
            Long facultyId,
            String facultyCode,
            String facultyName,
            Long academicYearId,
            DayOfWeekEnum dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            String classroom,
            boolean active
    ) {}

    public record TimetableRequest(
            @NotNull Long departmentId,
            @NotNull Long semesterId,
            @NotNull Long sectionId,
            @NotNull Long subjectId,
            @NotNull Long facultyId,
            Long academicYearId,
            @NotNull DayOfWeekEnum dayOfWeek,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @NotBlank String classroom
    ) {}

    public record ClassSessionDto(
            Long id,
            Long facultyAssignmentId,
            String subjectCode,
            String subjectName,
            String departmentCode,
            Integer semesterNumber,
            String sectionName,
            String facultyCode,
            String facultyName,
            LocalDate sessionDate,
            LocalTime startTime,
            LocalTime endTime,
            String topic,
            String room,
            SessionType sessionType,
            SessionStatus status,
            long presentCount,
            long absentCount
    ) {}

    public record CreateSessionRequest(
            @NotNull Long facultyAssignmentId,
            @NotNull LocalDate sessionDate,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            String topic,
            String room,
            SessionType sessionType
    ) {}

    public record AttendanceItemRequest(
            @NotNull Long studentDbId,
            @NotNull AttendanceStatus status,
            String remarks
    ) {}

    public record MarkAttendanceRequest(
            @NotNull Long facultyAssignmentId,
            Long classSessionId,
            LocalDate sessionDate,
            LocalTime startTime,
            LocalTime endTime,
            String topic,
            String room,
            @NotEmpty List<AttendanceItemRequest> records
    ) {}

    public record UpdateAttendanceRequest(
            @NotNull AttendanceStatus status,
            @NotBlank(message = "Reason is required when editing attendance") String reason,
            String remarks
    ) {}

    public record AttendanceRecordDto(
            Long id,
            Long classSessionId,
            LocalDate sessionDate,
            LocalTime startTime,
            LocalTime endTime,
            String topic,
            String subjectCode,
            String subjectName,
            String departmentCode,
            Integer semesterNumber,
            String sectionName,
            String facultyCode,
            String facultyName,
            Long studentDbId,
            String studentId,
            String studentName,
            AttendanceStatus status,
            String remarks,
            LocalDateTime markedAt
    ) {}

    public record AttendanceAuditDto(
            Long id,
            Long attendanceId,
            Long classSessionId,
            LocalDate sessionDate,
            String subjectName,
            String studentId,
            String studentName,
            String oldStatus,
            String newStatus,
            String changedByName,
            String changedByCode,
            String reason,
            LocalDateTime changedAt
    ) {}

    public record CorrectionRequestDto(
            Long id,
            Long attendanceId,
            String studentId,
            String studentName,
            String subjectName,
            LocalDate sessionDate,
            AttendanceStatus currentStatus,
            AttendanceStatus requestedStatus,
            String reason,
            CorrectionStatus status,
            String requestedByName,
            String reviewedByName,
            String reviewNotes,
            LocalDateTime createdAt,
            LocalDateTime reviewedAt
    ) {}

    public record CreateCorrectionRequest(
            @NotNull Long attendanceId,
            @NotNull AttendanceStatus requestedStatus,
            @NotBlank String reason
    ) {}

    public record ReviewCorrectionRequest(
            @NotNull CorrectionStatus status,
            String reviewNotes
    ) {}

    public record QrStartRequest(
            @NotNull Long facultyAssignmentId,
            String topic,
            String room,
            Integer expiryMinutes
    ) {}

    public record QrScanItemDto(
            Long id,
            String studentId,
            String studentName,
            LocalDateTime scannedAt,
            String ipAddress
    ) {}

    public record QrSessionDto(
            Long id,
            Long classSessionId,
            String token,
            String qrImageBase64,
            String subjectCode,
            String subjectName,
            String departmentCode,
            Integer semesterNumber,
            String sectionName,
            LocalDateTime expiresAt,
            boolean active,
            int scanCount,
            List<QrScanItemDto> scans
    ) {}

    public record QrScanRequest(
            @NotBlank(message = "QR token is required") String token
    ) {}

    public record NotificationDto(
            Long id,
            String title,
            String message,
            NotificationType type,
            TargetAudience targetAudience,
            String targetDepartmentCode,
            String targetSectionName,
            String senderName,
            boolean read,
            LocalDateTime createdAt
    ) {}

    public record SendNotificationRequest(
            @NotBlank String title,
            @NotBlank String message,
            NotificationType type,
            @NotNull TargetAudience targetAudience,
            Long targetDepartmentId,
            Long targetSectionId,
            Long recipientUserId
    ) {}

    public record LoginHistoryDto(
            Long id,
            String userCode,
            String fullName,
            String identifierUsed,
            String role,
            String ipAddress,
            boolean success,
            String failureReason,
            LocalDateTime loginAt
    ) {}

    public record AccountAuditDto(
            Long id,
            String targetUserCode,
            String targetEmail,
            String targetRole,
            AccountAuditAction action,
            String actorUserCode,
            String details,
            EmailDeliveryStatus emailDeliveryStatus,
            LocalDateTime createdAt
    ) {}

    public record SystemSettingDto(
            String key,
            String value,
            String description,
            String updatedBy,
            LocalDateTime updatedAt
    ) {}

    public record UpdateSettingsRequest(
            @NotEmpty Map<String, String> settings
    ) {}

    public record ContactRequest(
            @NotBlank String name,
            @NotBlank String email,
            @NotBlank String subject,
            @NotBlank String message
    ) {}

    public record TestEmailRequest(
            @NotBlank(message = "Recipient email is required") @jakarta.validation.constraints.Email(message = "Invalid recipient email") String recipientEmail
    ) {}

    public record TestEmailResponse(
            boolean delivered,
            String recipientEmail,
            String subject,
            String message,
            String errorMessage,
            LocalDateTime testedAt
    ) {}
}
