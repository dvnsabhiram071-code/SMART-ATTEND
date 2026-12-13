package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.AnalyticsDtos.LowAttendanceStudentDto;
import com.kishkinda.smartattend.dto.OperationsDtos.*;
import com.kishkinda.smartattend.entity.*;
import com.kishkinda.smartattend.entity.Enums.*;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.*;
import com.kishkinda.smartattend.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Service
public class AttendanceService {
    private final ClassSessionRepository sessionRepository;
    private final AttendanceRepository attendanceRepository;
    private final AttendanceAuditRepository auditRepository;
    private final AttendanceCorrectionRequestRepository correctionRepository;
    private final FacultyAssignmentRepository assignmentRepository;
    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final SystemSettingRepository settingRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;

    public AttendanceService(
            ClassSessionRepository sessionRepository,
            AttendanceRepository attendanceRepository,
            AttendanceAuditRepository auditRepository,
            AttendanceCorrectionRequestRepository correctionRepository,
            FacultyAssignmentRepository assignmentRepository,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            UserRepository userRepository,
            SystemSettingRepository settingRepository,
            NotificationService notificationService,
            EmailService emailService) {
        this.sessionRepository = sessionRepository;
        this.attendanceRepository = attendanceRepository;
        this.auditRepository = auditRepository;
        this.correctionRepository = correctionRepository;
        this.assignmentRepository = assignmentRepository;
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.settingRepository = settingRepository;
        this.notificationService = notificationService;
        this.emailService = emailService;
    }

    @Transactional
    public ClassSessionDto createSession(CreateSessionRequest req, UserPrincipal actor) {
        FacultyAssignment fa = assignmentRepository.findById(req.facultyAssignmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty assignment not found"));

        enforceFacultyAssignmentOwnership(fa, actor);

        User user = userRepository.findById(actor.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));

        ClassSession cs = new ClassSession();
        cs.setFacultyAssignment(fa);
        cs.setSessionDate(req.sessionDate());
        cs.setStartTime(req.startTime());
        cs.setEndTime(req.endTime());
        cs.setTopic(req.topic());
        cs.setRoom(req.room());
        cs.setSessionType(req.sessionType() != null ? req.sessionType() : SessionType.MANUAL);
        cs.setStatus(SessionStatus.OPEN);
        cs.setCreatedBy(user);
        return toSessionDto(sessionRepository.save(cs));
    }

    @Transactional
    public Map<String, Object> markAttendance(MarkAttendanceRequest req, UserPrincipal actor) {
        FacultyAssignment fa = assignmentRepository.findById(req.facultyAssignmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty assignment not found"));

        enforceFacultyAssignmentOwnership(fa, actor);

        User marker = userRepository.findById(actor.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));

        ClassSession session;
        if (req.classSessionId() != null) {
            session = sessionRepository.findById(req.classSessionId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Class session not found"));
            if (!session.getFacultyAssignment().getId().equals(fa.getId())) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Class session does not match assignment");
            }
        } else {
            session = new ClassSession();
            session.setFacultyAssignment(fa);
            session.setSessionDate(req.sessionDate() != null ? req.sessionDate() : LocalDate.now());
            session.setStartTime(req.startTime() != null ? req.startTime() : LocalTime.now().withSecond(0).withNano(0));
            session.setEndTime(req.endTime() != null ? req.endTime() : session.getStartTime().plusHours(1));
            session.setTopic(req.topic() != null ? req.topic() : fa.getSubject().getName() + " Lecture");
            session.setRoom(req.room() != null ? req.room() : "Block A");
            session.setSessionType(SessionType.MANUAL);
            session.setStatus(SessionStatus.COMPLETED);
            session.setCreatedBy(marker);
            session = sessionRepository.save(session);
        }

        int presentCount = 0;
        int absentCount = 0;
        Set<Long> seenStudentIds = new HashSet<>();

        for (AttendanceItemRequest item : req.records()) {
            if (!seenStudentIds.add(item.studentDbId())) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Duplicate student entry in attendance payload");
            }
            Student student = studentRepository.findById(item.studentDbId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found: " + item.studentDbId()));

            if (!student.getDepartment().getId().equals(fa.getDepartment().getId())
                    || !student.getCurrentSemester().getId().equals(fa.getSemester().getId())
                    || !student.getCurrentSection().getId().equals(fa.getSection().getId())) {
                throw new AppException(HttpStatus.BAD_REQUEST,
                        "Student " + student.getStudentId() + " does not belong to the allocated section");
            }

            Attendance existing = attendanceRepository.findByClassSessionIdAndStudentId(session.getId(), student.getId())
                    .orElse(null);

            if (existing != null) {
                if (existing.getStatus() != item.status()) {
                    recordAudit(existing, session, student, existing.getStatus().name(), item.status().name(),
                            marker, "Updated during session marking");
                    existing.setStatus(item.status());
                }
                existing.setRemarks(item.remarks());
                existing.setMarkedBy(marker);
                attendanceRepository.save(existing);
            } else {
                Attendance att = new Attendance();
                att.setClassSession(session);
                att.setStudent(student);
                att.setStatus(item.status());
                att.setRemarks(item.remarks());
                att.setMarkedBy(marker);
                att = attendanceRepository.save(att);
                recordAudit(att, session, student, null, item.status().name(), marker, "Initial attendance marked");
            }

            if (item.status() == AttendanceStatus.PRESENT || item.status() == AttendanceStatus.LATE) {
                presentCount++;
            } else {
                absentCount++;
            }
        }

        session.setStatus(SessionStatus.COMPLETED);
        sessionRepository.save(session);

        return Map.of(
                "sessionId", session.getId(),
                "totalMarked", seenStudentIds.size(),
                "presentCount", presentCount,
                "absentCount", absentCount,
                "message", "Attendance saved successfully"
        );
    }

    @Transactional
    public AttendanceRecordDto updateAttendance(Long attendanceId, UpdateAttendanceRequest req, UserPrincipal actor) {
        Attendance att = attendanceRepository.findById(attendanceId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Attendance record not found"));

        enforceFacultyAssignmentOwnership(att.getClassSession().getFacultyAssignment(), actor);

        User editor = userRepository.findById(actor.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));

        String oldStatus = att.getStatus().name();
        att.setStatus(req.status());
        if (req.remarks() != null) att.setRemarks(req.remarks());
        att.setMarkedBy(editor);
        att = attendanceRepository.save(att);

        recordAudit(att, att.getClassSession(), att.getStudent(), oldStatus, req.status().name(), editor, req.reason());
        return toRecordDto(att);
    }

    @Transactional(readOnly = true)
    public List<AttendanceRecordDto> getFilteredAttendance(
            Long departmentId, Long semesterId, Long sectionId, Long subjectId,
            Long facultyId, Long studentDbId, LocalDate startDate, LocalDate endDate) {
        return attendanceRepository.findFiltered(departmentId, semesterId, sectionId, subjectId, facultyId,
                        studentDbId, startDate, endDate)
                .stream().map(this::toRecordDto).toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceRecordDto> getFilteredAttendanceScoped(
            Long departmentId, Long semesterId, Long sectionId, Long subjectId,
            Long facultyId, Long studentDbId, LocalDate startDate, LocalDate endDate, UserPrincipal actor) {
        Long effectiveFacultyId = facultyId;
        Long effectiveStudentId = studentDbId;
        if (actor != null && actor.getRole() == Role.FACULTY) {
            Faculty faculty = facultyRepository.findByUserId(actor.getId())
                    .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Faculty profile not found"));
            effectiveFacultyId = faculty.getId();
        } else if (actor != null && actor.getRole() == Role.STUDENT) {
            Student student = studentRepository.findByUserId(actor.getId())
                    .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Student profile not found"));
            effectiveStudentId = student.getId();
        }
        return getFilteredAttendance(departmentId, semesterId, sectionId, subjectId,
                effectiveFacultyId, effectiveStudentId, startDate, endDate);
    }

    @Transactional(readOnly = true)
    public List<AttendanceRecordDto> getSessionAttendance(Long sessionId, UserPrincipal actor) {
        ClassSession cs = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Class session not found"));
        if (actor != null && actor.getRole() == Role.FACULTY) {
            enforceFacultyAssignmentOwnership(cs.getFacultyAssignment(), actor);
        }
        return attendanceRepository.findByClassSessionId(sessionId).stream().map(this::toRecordDto).toList();
    }

    @Transactional(readOnly = true)
    public List<ClassSessionDto> getSessionsForFaculty(Long facultyId) {
        return sessionRepository.findByFacultyAssignmentFacultyIdOrderBySessionDateDescStartTimeDesc(facultyId)
                .stream().map(this::toSessionDto).toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceAuditDto> getAuditHistory() {
        return auditRepository.findAllByOrderByChangedAtDesc().stream().map(a -> new AttendanceAuditDto(
                a.getId(),
                a.getAttendance() != null ? a.getAttendance().getId() : null,
                a.getClassSession().getId(),
                a.getClassSession().getSessionDate(),
                a.getClassSession().getFacultyAssignment().getSubject().getName(),
                a.getStudent().getStudentId(),
                a.getStudent().getFullName(),
                a.getOldStatus(),
                a.getNewStatus(),
                a.getChangedBy().getFullName(),
                a.getChangedBy().getUserCode(),
                a.getReason(),
                a.getChangedAt()
        )).toList();
    }

    // --- Correction Requests ---
    @Transactional(readOnly = true)
    public List<CorrectionRequestDto> getCorrectionRequests() {
        return correctionRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toCorrectionDto).toList();
    }

    @Transactional
    public CorrectionRequestDto createCorrectionRequest(CreateCorrectionRequest req, UserPrincipal actor) {
        Attendance att = attendanceRepository.findById(req.attendanceId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Attendance record not found"));
        if (actor.getRole() == Role.STUDENT && !att.getStudent().getUser().getId().equals(actor.getId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Access denied: You can only request corrections for your own attendance records");
        }
        if (actor.getRole() == Role.FACULTY) {
            enforceFacultyAssignmentOwnership(att.getClassSession().getFacultyAssignment(), actor);
        }
        User user = userRepository.findById(actor.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));

        AttendanceCorrectionRequest cr = new AttendanceCorrectionRequest();
        cr.setAttendance(att);
        cr.setRequestedBy(user);
        cr.setRequestedStatus(req.requestedStatus());
        cr.setReason(req.reason());
        cr.setStatus(CorrectionStatus.PENDING);
        return toCorrectionDto(correctionRepository.save(cr));
    }

    @Transactional
    public CorrectionRequestDto reviewCorrectionRequest(Long id, ReviewCorrectionRequest req, UserPrincipal reviewer) {
        AttendanceCorrectionRequest cr = correctionRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Correction request not found"));
        User admin = userRepository.findById(reviewer.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Reviewer not found"));

        cr.setStatus(req.status());
        cr.setReviewedBy(admin);
        cr.setReviewNotes(req.reviewNotes());
        cr.setReviewedAt(LocalDateTime.now());
        correctionRepository.save(cr);

        if (req.status() == CorrectionStatus.APPROVED) {
            Attendance att = cr.getAttendance();
            String oldStatus = att.getStatus().name();
            att.setStatus(cr.getRequestedStatus());
            att.setRemarks("Approved correction: " + cr.getReason());
            attendanceRepository.save(att);
            recordAudit(att, att.getClassSession(), att.getStudent(), oldStatus, cr.getRequestedStatus().name(),
                    admin, "Correction Request #" + cr.getId() + " approved: " + cr.getReason());
        }
        return toCorrectionDto(cr);
    }

    // --- Low Attendance ---
    @Transactional(readOnly = true)
    public List<LowAttendanceStudentDto> getLowAttendanceStudents(Double thresholdOverride, Long departmentId) {
        double threshold = thresholdOverride != null ? thresholdOverride : getConfiguredThreshold();
        List<Student> students = studentRepository.findAll();
        List<LowAttendanceStudentDto> result = new ArrayList<>();
        for (Student s : students) {
            if (departmentId != null && !s.getDepartment().getId().equals(departmentId)) continue;
            List<Attendance> recs = attendanceRepository.findByStudentIdOrderByClassSessionSessionDateDescClassSessionStartTimeDesc(s.getId());
            if (recs.isEmpty()) continue;
            long present = recs.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
            long total = recs.size();
            double pct = Math.round((present * 10000.0 / total)) / 100.0;
            if (pct < threshold) {
                result.add(new LowAttendanceStudentDto(
                        s.getId(), s.getStudentId(), s.getFullName(), s.getEmail(),
                        s.getDepartment().getCode(), s.getCurrentSemester().getSemesterNumber(),
                        s.getCurrentSection().getName(), present, total, pct, threshold
                ));
            }
        }
        result.sort(Comparator.comparingDouble(LowAttendanceStudentDto::percentage));
        return result;
    }

    @Transactional
    public Map<String, Object> sendLowAttendanceAlerts(Double thresholdOverride, UserPrincipal adminPrincipal) {
        double threshold = thresholdOverride != null ? thresholdOverride : getConfiguredThreshold();
        List<LowAttendanceStudentDto> lowList = getLowAttendanceStudents(threshold, null);
        User admin = userRepository.findById(adminPrincipal.getId()).orElse(null);

        for (LowAttendanceStudentDto item : lowList) {
            Student s = studentRepository.findById(item.studentDbId()).orElse(null);
            if (s == null) continue;
            notificationService.sendDirectNotification(
                    "Low Attendance Warning (" + item.percentage() + "%)",
                    "Your attendance is currently " + item.percentage() + "% (" + item.presentCount() + "/"
                            + item.totalClasses() + " classes), which is below the " + (int) threshold + "% requirement.",
                    NotificationType.ATTENDANCE_ALERT,
                    s.getUser(),
                    admin
            );
            emailService.sendLowAttendanceAlert(s.getEmail(), s.getFullName(), s.getStudentId(), item.percentage(), threshold);
        }
        return Map.of("alertsSent", lowList.size(), "threshold", threshold);
    }

    public double getConfiguredThreshold() {
        return settingRepository.findBySettingKey("ATTENDANCE_THRESHOLD")
                .map(s -> Double.parseDouble(s.getSettingValue()))
                .orElse(75.0);
    }

    public void enforceFacultyAssignmentOwnership(FacultyAssignment fa, UserPrincipal actor) {
        if (actor.getRole() == Role.ADMIN) return;
        Faculty faculty = facultyRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Faculty profile not found"));
        if (!fa.getFaculty().getId().equals(faculty.getId())) {
            throw new AppException(HttpStatus.FORBIDDEN,
                    "Access denied: You can only manage attendance for classes allocated to you by Admin");
        }
    }

    private void recordAudit(Attendance att, ClassSession session, Student student, String oldStatus,
                             String newStatus, User changedBy, String reason) {
        AttendanceAudit audit = new AttendanceAudit();
        audit.setAttendance(att);
        audit.setClassSession(session);
        audit.setStudent(student);
        audit.setOldStatus(oldStatus);
        audit.setNewStatus(newStatus);
        audit.setChangedBy(changedBy);
        audit.setReason(reason);
        auditRepository.save(audit);
    }

    public ClassSessionDto toSessionDto(ClassSession cs) {
        FacultyAssignment fa = cs.getFacultyAssignment();
        List<Attendance> list = attendanceRepository.findByClassSessionId(cs.getId());
        long present = list.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
        long absent = list.stream().filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count();
        return new ClassSessionDto(
                cs.getId(), fa.getId(), fa.getSubject().getSubjectCode(), fa.getSubject().getName(),
                fa.getDepartment().getCode(), fa.getSemester().getSemesterNumber(), fa.getSection().getName(),
                fa.getFaculty().getFacultyId(), fa.getFaculty().getFullName(),
                cs.getSessionDate(), cs.getStartTime(), cs.getEndTime(), cs.getTopic(), cs.getRoom(),
                cs.getSessionType(), cs.getStatus(), present, absent
        );
    }

    public AttendanceRecordDto toRecordDto(Attendance a) {
        ClassSession cs = a.getClassSession();
        FacultyAssignment fa = cs.getFacultyAssignment();
        return new AttendanceRecordDto(
                a.getId(), cs.getId(), cs.getSessionDate(), cs.getStartTime(), cs.getEndTime(),
                cs.getTopic(), fa.getSubject().getSubjectCode(), fa.getSubject().getName(),
                fa.getDepartment().getCode(), fa.getSemester().getSemesterNumber(), fa.getSection().getName(),
                fa.getFaculty().getFacultyId(), fa.getFaculty().getFullName(),
                a.getStudent().getId(), a.getStudent().getStudentId(), a.getStudent().getFullName(),
                a.getStatus(), a.getRemarks(), a.getMarkedAt()
        );
    }

    private CorrectionRequestDto toCorrectionDto(AttendanceCorrectionRequest cr) {
        Attendance att = cr.getAttendance();
        return new CorrectionRequestDto(
                cr.getId(), att.getId(), att.getStudent().getStudentId(), att.getStudent().getFullName(),
                att.getClassSession().getFacultyAssignment().getSubject().getName(),
                att.getClassSession().getSessionDate(), att.getStatus(), cr.getRequestedStatus(),
                cr.getReason(), cr.getStatus(), cr.getRequestedBy().getFullName(),
                cr.getReviewedBy() != null ? cr.getReviewedBy().getFullName() : null,
                cr.getReviewNotes(), cr.getCreatedAt(), cr.getReviewedAt()
        );
    }
}
