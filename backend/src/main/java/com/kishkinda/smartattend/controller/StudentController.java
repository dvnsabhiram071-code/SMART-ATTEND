package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AnalyticsDtos.StudentDashboardDto;
import com.kishkinda.smartattend.dto.OperationsDtos.AttendanceRecordDto;
import com.kishkinda.smartattend.dto.OperationsDtos.NotificationDto;
import com.kishkinda.smartattend.dto.OperationsDtos.TimetableDto;
import com.kishkinda.smartattend.dto.PeopleDtos.StudentDto;
import com.kishkinda.smartattend.entity.Student;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/student")
@PreAuthorize("hasRole('STUDENT')")
public class StudentController {
    private final DashboardService dashboardService;
    private final StudentService studentService;
    private final AttendanceService attendanceService;
    private final TimetableService timetableService;
    private final NotificationService notificationService;

    public StudentController(
            DashboardService dashboardService,
            StudentService studentService,
            AttendanceService attendanceService,
            TimetableService timetableService,
            NotificationService notificationService) {
        this.dashboardService = dashboardService;
        this.studentService = studentService;
        this.attendanceService = attendanceService;
        this.timetableService = timetableService;
        this.notificationService = notificationService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<StudentDashboardDto> dashboard(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(dashboardService.getStudentDashboard(principal));
    }

    @GetMapping("/profile")
    public ResponseEntity<StudentDto> profile(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(studentService.getMyProfile(principal.getId()));
    }

    @GetMapping("/attendance")
    public ResponseEntity<List<AttendanceRecordDto>> attendance(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        Student s = studentService.getStudentEntityByUserId(principal.getId());
        return ResponseEntity.ok(attendanceService.getFilteredAttendance(
                null, null, null, subjectId, null, s.getId(), startDate, endDate));
    }

    @GetMapping("/timetable")
    @Transactional(readOnly = true)
    public ResponseEntity<List<TimetableDto>> timetable(@AuthenticationPrincipal UserPrincipal principal) {
        Student s = studentService.getStudentEntityByUserId(principal.getId());
        return ResponseEntity.ok(timetableService.getTimetables(
                s.getDepartment().getId(), s.getCurrentSemester().getId(), s.getCurrentSection().getId(), null));
    }

    @GetMapping("/notifications")
    public ResponseEntity<List<NotificationDto>> notifications(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(notificationService.getNotificationsForUser(principal));
    }
}
