package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AnalyticsDtos.FacultyDashboardDto;
import com.kishkinda.smartattend.dto.OperationsDtos.*;
import com.kishkinda.smartattend.dto.PeopleDtos.*;
import com.kishkinda.smartattend.entity.Faculty;
import com.kishkinda.smartattend.entity.FacultyAssignment;
import com.kishkinda.smartattend.entity.Student;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.FacultyAssignmentRepository;
import com.kishkinda.smartattend.repository.StudentRepository;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/faculty")
@PreAuthorize("hasRole('FACULTY')")
public class FacultyController {
    private final DashboardService dashboardService;
    private final FacultyService facultyService;
    private final StudentService studentService;
    private final TimetableService timetableService;
    private final AttendanceService attendanceService;
    private final FacultyAssignmentRepository assignmentRepository;
    private final StudentRepository studentRepository;

    public FacultyController(
            DashboardService dashboardService,
            FacultyService facultyService,
            StudentService studentService,
            TimetableService timetableService,
            AttendanceService attendanceService,
            FacultyAssignmentRepository assignmentRepository,
            StudentRepository studentRepository) {
        this.dashboardService = dashboardService;
        this.facultyService = facultyService;
        this.studentService = studentService;
        this.timetableService = timetableService;
        this.attendanceService = attendanceService;
        this.assignmentRepository = assignmentRepository;
        this.studentRepository = studentRepository;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<FacultyDashboardDto> dashboard(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(dashboardService.getFacultyDashboard(principal));
    }

    @GetMapping("/profile")
    public ResponseEntity<FacultyDto> profile(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(facultyService.getMyProfile(principal.getId()));
    }

    @GetMapping("/assignments")
    public ResponseEntity<List<FacultyAssignmentDto>> assignments(@AuthenticationPrincipal UserPrincipal principal) {
        Faculty f = facultyService.getFacultyEntityByUserId(principal.getId());
        return ResponseEntity.ok(facultyService.getAllAssignments(f.getId()));
    }

    @GetMapping("/students")
    @Transactional(readOnly = true)
    public ResponseEntity<List<StudentDto>> assignedStudents(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long assignmentId,
            @RequestParam(required = false) String search) {
        Faculty f = facultyService.getFacultyEntityByUserId(principal.getId());
        List<FacultyAssignment> assignments = assignmentRepository.findByFacultyIdAndActiveTrue(f.getId());

        if (assignmentId != null) {
            FacultyAssignment chosen = assignments.stream()
                    .filter(a -> a.getId().equals(assignmentId))
                    .findFirst()
                    .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Not assigned to this class"));
            assignments = List.of(chosen);
        }

        Map<Long, Student> unique = new LinkedHashMap<>();
        for (FacultyAssignment fa : assignments) {
            List<Student> list = studentRepository.findByDepartmentIdAndCurrentSemesterIdAndCurrentSectionIdOrderByStudentIdAsc(
                    fa.getDepartment().getId(), fa.getSemester().getId(), fa.getSection().getId());
            for (Student s : list) {
                if (search != null && !search.isBlank()) {
                    String q = search.toLowerCase();
                    if (!s.getFullName().toLowerCase().contains(q) && !s.getStudentId().toLowerCase().contains(q)) {
                        continue;
                    }
                }
                unique.putIfAbsent(s.getId(), s);
            }
        }
        return ResponseEntity.ok(unique.values().stream().map(studentService::toDtoWithAttendance).toList());
    }

    @GetMapping("/timetable")
    public ResponseEntity<List<TimetableDto>> timetable(@AuthenticationPrincipal UserPrincipal principal) {
        Faculty f = facultyService.getFacultyEntityByUserId(principal.getId());
        return ResponseEntity.ok(timetableService.getTimetables(null, null, null, f.getId()));
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<ClassSessionDto>> sessions(@AuthenticationPrincipal UserPrincipal principal) {
        Faculty f = facultyService.getFacultyEntityByUserId(principal.getId());
        return ResponseEntity.ok(attendanceService.getSessionsForFaculty(f.getId()));
    }

    @GetMapping("/attendance-history")
    public ResponseEntity<List<AttendanceRecordDto>> history(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long subjectId) {
        Faculty f = facultyService.getFacultyEntityByUserId(principal.getId());
        return ResponseEntity.ok(attendanceService.getFilteredAttendance(null, null, null, subjectId, f.getId(), null, null, null));
    }
}
