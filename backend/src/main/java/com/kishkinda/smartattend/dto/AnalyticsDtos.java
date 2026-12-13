package com.kishkinda.smartattend.dto;

import java.time.LocalDate;
import java.util.List;

public final class AnalyticsDtos {
    private AnalyticsDtos() {}

    public record DailyTrendPoint(LocalDate date, String label, long present, long absent, double percentage) {}
    public record DeptComparisonPoint(String departmentCode, String departmentName, long totalStudents, double attendancePercentage) {}
    public record DistributionSlice(String label, long count, String color) {}
    public record MonthlyAttendancePoint(String month, long present, long absent, long total, double percentage) {}

    public record SubjectAttendanceSummary(
            Long subjectId,
            String subjectCode,
            String subjectName,
            long present,
            long absent,
            long total,
            double percentage,
            boolean belowThreshold,
            int classesNeededFor75
    ) {}

    public record LowAttendanceStudentDto(
            Long studentDbId,
            String studentId,
            String fullName,
            String email,
            String departmentCode,
            Integer semesterNumber,
            String sectionName,
            long presentCount,
            long totalClasses,
            double percentage,
            double threshold
    ) {}

    public record RecentActivityDto(String title, String subtitle, String timestamp, String category) {}

    public record AdminDashboardDto(
            String activeAcademicYear,
            long totalStudents,
            long totalFaculty,
            long totalDepartments,
            long totalSubjects,
            long totalSections,
            long todayPresent,
            long todayAbsent,
            double overallAttendancePercentage,
            long studentsBelowThreshold,
            double threshold,
            List<DailyTrendPoint> dailyTrend,
            List<DeptComparisonPoint> departmentComparison,
            List<DistributionSlice> distribution,
            List<LowAttendanceStudentDto> lowAttendanceAlerts,
            List<RecentActivityDto> recentActivities
    ) {}

    public record FacultyDashboardDto(
            String facultyId,
            String fullName,
            String departmentName,
            String designation,
            long assignedSubjectsCount,
            long assignedSectionsCount,
            long todayClassesCount,
            long completedSessionsCount,
            long pendingTodayCount,
            double averageClassAttendance,
            List<OperationsDtos.TimetableDto> todayTimetable,
            List<OperationsDtos.ClassSessionDto> recentSessions
    ) {}

    public record StudentDashboardDto(
            String studentId,
            String fullName,
            String departmentCode,
            String departmentName,
            Integer semesterNumber,
            String sectionName,
            double overallPercentage,
            long presentClasses,
            long absentClasses,
            long totalClasses,
            double threshold,
            boolean belowThreshold,
            int classesNeededFor75,
            List<SubjectAttendanceSummary> subjectSummaries,
            List<MonthlyAttendancePoint> monthlyTrend,
            List<OperationsDtos.TimetableDto> todayTimetable,
            List<OperationsDtos.AttendanceRecordDto> recentAttendance
    ) {}

    public record ReportSummaryDto(
            String reportTitle,
            String reportType,
            long totalRecords,
            long presentCount,
            long absentCount,
            double averagePercentage,
            List<ReportRowDto> rows
    ) {}

    public record ReportRowDto(
            String primaryCode,
            String primaryName,
            String secondaryInfo,
            String contextInfo,
            long present,
            long absent,
            long total,
            double percentage,
            String status
    ) {}

    public record AiAskRequest(
            String question,
            String contextScope
    ) {}

    public record AiAskResponse(
            String answer,
            String role,
            String modelUsed,
            boolean liveGroqResponse,
            Object verifiedMetrics
    ) {}

    public record AiInsightsDto(
            String summary,
            List<String> highlights,
            List<String> recommendations,
            boolean liveGroqResponse,
            Object verifiedMetrics
    ) {}
}
