package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.AnalyticsDtos.*;
import com.kishkinda.smartattend.dto.OperationsDtos.AttendanceRecordDto;
import com.kishkinda.smartattend.dto.OperationsDtos.ClassSessionDto;
import com.kishkinda.smartattend.dto.OperationsDtos.TimetableDto;
import com.kishkinda.smartattend.entity.*;
import com.kishkinda.smartattend.entity.Enums.AttendanceStatus;
import com.kishkinda.smartattend.entity.Enums.DayOfWeekEnum;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.*;
import com.kishkinda.smartattend.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DashboardService {
    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;
    private final DepartmentRepository departmentRepository;
    private final SubjectRepository subjectRepository;
    private final SectionRepository sectionRepository;
    private final AcademicYearRepository academicYearRepository;
    private final AttendanceRepository attendanceRepository;
    private final ClassSessionRepository classSessionRepository;
    private final FacultyAssignmentRepository assignmentRepository;
    private final TimetableRepository timetableRepository;
    private final AttendanceAuditRepository auditRepository;
    private final AttendanceService attendanceService;
    private final TimetableService timetableService;

    public DashboardService(
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            DepartmentRepository departmentRepository,
            SubjectRepository subjectRepository,
            SectionRepository sectionRepository,
            AcademicYearRepository academicYearRepository,
            AttendanceRepository attendanceRepository,
            ClassSessionRepository classSessionRepository,
            FacultyAssignmentRepository assignmentRepository,
            TimetableRepository timetableRepository,
            AttendanceAuditRepository auditRepository,
            AttendanceService attendanceService,
            TimetableService timetableService) {
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.departmentRepository = departmentRepository;
        this.subjectRepository = subjectRepository;
        this.sectionRepository = sectionRepository;
        this.academicYearRepository = academicYearRepository;
        this.attendanceRepository = attendanceRepository;
        this.classSessionRepository = classSessionRepository;
        this.assignmentRepository = assignmentRepository;
        this.timetableRepository = timetableRepository;
        this.auditRepository = auditRepository;
        this.attendanceService = attendanceService;
        this.timetableService = timetableService;
    }

    @Transactional(readOnly = true)
    public AdminDashboardDto getAdminDashboard(Long academicYearId) {
        String activeYear = academicYearId != null
                ? academicYearRepository.findById(academicYearId).map(AcademicYear::getYearLabel).orElse("2026-2027")
                : academicYearRepository.findByActiveTrue().map(AcademicYear::getYearLabel).orElse("2026-2027");

        long totalStudents = studentRepository.count();
        long totalFaculty = facultyRepository.count();
        long totalDepartments = departmentRepository.count();
        long totalSubjects = subjectRepository.count();
        long totalSections = sectionRepository.count();

        LocalDate today = LocalDate.now();
        List<Attendance> allAttendance = attendanceRepository.findAll();
        long todayPresent = allAttendance.stream()
                .filter(a -> a.getClassSession().getSessionDate().equals(today)
                        && (a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE))
                .count();
        long todayAbsent = allAttendance.stream()
                .filter(a -> a.getClassSession().getSessionDate().equals(today) && a.getStatus() == AttendanceStatus.ABSENT)
                .count();

        long totalPresent = allAttendance.stream()
                .filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
        long totalAbsent = allAttendance.stream()
                .filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count();
        long totalExcused = allAttendance.stream()
                .filter(a -> a.getStatus() == AttendanceStatus.EXCUSED).count();
        long totalAll = allAttendance.size();
        double overallPct = totalAll == 0 ? 0.0 : round2(totalPresent * 100.0 / totalAll);

        double threshold = attendanceService.getConfiguredThreshold();
        List<LowAttendanceStudentDto> lowList = attendanceService.getLowAttendanceStudents(threshold, null);

        // Daily trend (last 10 days with activity or calendar days)
        List<DailyTrendPoint> dailyTrend = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd MMM");
        for (int i = 9; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            List<Attendance> dayList = allAttendance.stream()
                    .filter(a -> a.getClassSession().getSessionDate().equals(d)).toList();
            long p = dayList.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
            long ab = dayList.stream().filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count();
            double pct = dayList.isEmpty() ? 0.0 : round2(p * 100.0 / dayList.size());
            dailyTrend.add(new DailyTrendPoint(d, d.format(fmt), p, ab, pct));
        }

        // Department comparison
        List<DeptComparisonPoint> deptComp = departmentRepository.findAll().stream().map(dept -> {
            long deptStu = studentRepository.countByDepartmentId(dept.getId());
            List<Attendance> deptAtt = allAttendance.stream()
                    .filter(a -> a.getClassSession().getFacultyAssignment().getDepartment().getId().equals(dept.getId()))
                    .toList();
            long dp = deptAtt.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
            double pct = deptAtt.isEmpty() ? 0.0 : round2(dp * 100.0 / deptAtt.size());
            return new DeptComparisonPoint(dept.getCode(), dept.getName(), deptStu, pct);
        }).toList();

        List<DistributionSlice> distribution = List.of(
                new DistributionSlice("Present", totalPresent, "#10B981"),
                new DistributionSlice("Absent", totalAbsent, "#EF4444"),
                new DistributionSlice("Excused", totalExcused, "#F59E0B")
        );

        List<RecentActivityDto> recent = new ArrayList<>();
        classSessionRepository.findAll().stream()
                .sorted(Comparator.comparing(ClassSession::getCreatedAt).reversed())
                .limit(5)
                .forEach(cs -> recent.add(new RecentActivityDto(
                        cs.getFacultyAssignment().getSubject().getName() + " (" + cs.getFacultyAssignment().getDepartment().getCode()
                                + " " + cs.getFacultyAssignment().getSection().getName() + ")",
                        "Marked by " + cs.getFacultyAssignment().getFaculty().getFullName() + " on " + cs.getSessionDate(),
                        cs.getCreatedAt().toString(),
                        cs.getSessionType().name()
                )));
        auditRepository.findAllByOrderByChangedAtDesc().stream().limit(3).forEach(au -> recent.add(new RecentActivityDto(
                "Attendance Audit: " + au.getStudent().getStudentId(),
                (au.getOldStatus() != null ? au.getOldStatus() + " -> " : "") + au.getNewStatus() + " (" + au.getReason() + ")",
                au.getChangedAt().toString(),
                "AUDIT"
        )));

        return new AdminDashboardDto(
                activeYear, totalStudents, totalFaculty, totalDepartments, totalSubjects, totalSections,
                todayPresent, todayAbsent, overallPct, lowList.size(), threshold,
                dailyTrend, deptComp, distribution,
                lowList.stream().limit(6).toList(),
                recent
        );
    }

    @Transactional(readOnly = true)
    public FacultyDashboardDto getFacultyDashboard(UserPrincipal actor) {
        Faculty faculty = facultyRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty profile not found"));

        List<FacultyAssignment> assignments = assignmentRepository.findByFacultyIdAndActiveTrue(faculty.getId());
        long subjectsCount = assignments.stream().map(a -> a.getSubject().getId()).distinct().count();
        long sectionsCount = assignments.stream().map(a -> a.getSection().getId()).distinct().count();

        List<Timetable> allSlots = timetableRepository.findByFacultyIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(faculty.getId());
        DayOfWeekEnum todayDay = toDayEnum(LocalDate.now().getDayOfWeek());
        List<TimetableDto> todaySlots = allSlots.stream()
                .filter(t -> todayDay != null && t.getDayOfWeek() == todayDay)
                .map(timetableService::toDto)
                .toList();

        List<ClassSession> sessions = classSessionRepository.findByFacultyAssignmentFacultyIdOrderBySessionDateDescStartTimeDesc(faculty.getId());
        long todayDone = classSessionRepository.countByFacultyAssignmentFacultyIdAndSessionDate(faculty.getId(), LocalDate.now());
        long pendingToday = Math.max(0, todaySlots.size() - todayDone);

        List<Attendance> facAtt = attendanceRepository.findFiltered(null, null, null, null, faculty.getId(), null, null, null);
        long present = facAtt.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
        double avgPct = facAtt.isEmpty() ? 0.0 : round2(present * 100.0 / facAtt.size());

        List<ClassSessionDto> recentSessions = sessions.stream().limit(6).map(attendanceService::toSessionDto).toList();

        return new FacultyDashboardDto(
                faculty.getFacultyId(), faculty.getFullName(), faculty.getDepartment().getName(),
                faculty.getDesignation(), subjectsCount, sectionsCount, todaySlots.size(),
                sessions.size(), pendingToday, avgPct, todaySlots, recentSessions
        );
    }

    @Transactional(readOnly = true)
    public StudentDashboardDto getStudentDashboard(UserPrincipal actor) {
        Student student = studentRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student profile not found"));

        List<Attendance> records = attendanceRepository
                .findByStudentIdOrderByClassSessionSessionDateDescClassSessionStartTimeDesc(student.getId());

        long present = records.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
        long absent = records.stream().filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count();
        long total = records.size();
        double overallPct = total == 0 ? 0.0 : round2(present * 100.0 / total);
        double threshold = attendanceService.getConfiguredThreshold();
        int needed = classesNeededForThreshold(present, total, threshold / 100.0);

        // Subject-wise summary
        Map<Long, List<Attendance>> bySubject = records.stream()
                .collect(Collectors.groupingBy(a -> a.getClassSession().getFacultyAssignment().getSubject().getId()));
        List<SubjectAttendanceSummary> subjectSummaries = bySubject.values().stream().map(list -> {
            Subject sub = list.get(0).getClassSession().getFacultyAssignment().getSubject();
            long sp = list.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
            long sa = list.stream().filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count();
            long st = list.size();
            double spct = st == 0 ? 0.0 : round2(sp * 100.0 / st);
            return new SubjectAttendanceSummary(sub.getId(), sub.getSubjectCode(), sub.getName(),
                    sp, sa, st, spct, st > 0 && spct < threshold, classesNeededForThreshold(sp, st, threshold / 100.0));
        }).sorted(Comparator.comparing(SubjectAttendanceSummary::subjectCode)).toList();

        // Monthly trend
        Map<String, List<Attendance>> byMonth = records.stream()
                .collect(Collectors.groupingBy(a -> a.getClassSession().getSessionDate().format(DateTimeFormatter.ofPattern("MMM yyyy")),
                        LinkedHashMap::new, Collectors.toList()));
        List<MonthlyAttendancePoint> monthlyTrend = byMonth.entrySet().stream().map(e -> {
            long mp = e.getValue().stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
            long ma = e.getValue().stream().filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count();
            long mt = e.getValue().size();
            return new MonthlyAttendancePoint(e.getKey(), mp, ma, mt, mt == 0 ? 0.0 : round2(mp * 100.0 / mt));
        }).toList();

        DayOfWeekEnum todayDay = toDayEnum(LocalDate.now().getDayOfWeek());
        List<TimetableDto> todayTimetable = timetableRepository
                .findByDepartmentIdAndSemesterIdAndSectionIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(
                        student.getDepartment().getId(), student.getCurrentSemester().getId(), student.getCurrentSection().getId())
                .stream()
                .filter(t -> todayDay != null && t.getDayOfWeek() == todayDay)
                .map(timetableService::toDto)
                .toList();

        List<AttendanceRecordDto> recentAttendance = records.stream().limit(8).map(attendanceService::toRecordDto).toList();

        return new StudentDashboardDto(
                student.getStudentId(), student.getFullName(),
                student.getDepartment().getCode(), student.getDepartment().getName(),
                student.getCurrentSemester().getSemesterNumber(), student.getCurrentSection().getName(),
                overallPct, present, absent, total, threshold, total > 0 && overallPct < threshold, needed,
                subjectSummaries, monthlyTrend, todayTimetable, recentAttendance
        );
    }

    public static int classesNeededForThreshold(long present, long total, double targetRatio) {
        if (total == 0) return 0;
        if ((double) present / total >= targetRatio) return 0;
        // (present + x) / (total + x) >= targetRatio  =>  x >= (targetRatio * total - present) / (1 - targetRatio)
        double numerator = targetRatio * total - present;
        double denom = 1.0 - targetRatio;
        return (int) Math.max(0, Math.ceil(numerator / denom));
    }

    private DayOfWeekEnum toDayEnum(DayOfWeek dow) {
        return switch (dow) {
            case MONDAY -> DayOfWeekEnum.MONDAY;
            case TUESDAY -> DayOfWeekEnum.TUESDAY;
            case WEDNESDAY -> DayOfWeekEnum.WEDNESDAY;
            case THURSDAY -> DayOfWeekEnum.THURSDAY;
            case FRIDAY -> DayOfWeekEnum.FRIDAY;
            case SATURDAY -> DayOfWeekEnum.SATURDAY;
            default -> null;
        };
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
