package com.kishkinda.smartattend.entity;

public final class Enums {
    private Enums() {}

    public enum Role { ADMIN, FACULTY, STUDENT }
    public enum AccountStatus { PENDING_ACTIVATION, ACTIVE, INACTIVE, LOCKED }
    public enum Gender { MALE, FEMALE, OTHER }
    public enum EnrollmentStatus { ACTIVE, PROMOTED, TRANSFERRED, COMPLETED, DROPPED }
    public enum AttendanceStatus { PRESENT, ABSENT, LATE, EXCUSED }
    public enum SessionType { MANUAL, QR }
    public enum SessionStatus { SCHEDULED, OPEN, COMPLETED, CANCELLED }
    public enum DayOfWeekEnum { MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY }
    public enum NotificationType { ANNOUNCEMENT, TIMETABLE, ATTENDANCE_ALERT, SYSTEM, FACULTY_MSG }
    public enum TargetAudience { ALL, ALL_STUDENTS, ALL_FACULTY, DEPARTMENT, SECTION, USER }
    public enum VerificationPurpose { ACTIVATION, EMAIL_VERIFY }
    public enum CorrectionStatus { PENDING, APPROVED, REJECTED }
    public enum EmailDeliveryStatus { PENDING, SENT, FAILED, NOT_APPLICABLE }
    public enum AccountAuditAction {
        ADMIN_INITIALIZED,
        ACCOUNT_CREATED,
        CREDENTIALS_RESENT,
        FIRST_LOGIN_PASSWORD_CHANGED,
        STATUS_CHANGED
    }
}
