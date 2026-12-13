package com.kishkinda.smartattend.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.kishkinda.smartattend.dto.OperationsDtos.*;
import com.kishkinda.smartattend.entity.*;
import com.kishkinda.smartattend.entity.Enums.*;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.*;
import com.kishkinda.smartattend.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Service
public class QRService {
    private final QrSessionRepository qrSessionRepository;
    private final QrAttendanceScanRepository qrScanRepository;
    private final ClassSessionRepository classSessionRepository;
    private final FacultyAssignmentRepository assignmentRepository;
    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;
    private final AttendanceRepository attendanceRepository;
    private final UserRepository userRepository;
    private final AttendanceService attendanceService;

    public QRService(
            QrSessionRepository qrSessionRepository,
            QrAttendanceScanRepository qrScanRepository,
            ClassSessionRepository classSessionRepository,
            FacultyAssignmentRepository assignmentRepository,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            AttendanceRepository attendanceRepository,
            UserRepository userRepository,
            AttendanceService attendanceService) {
        this.qrSessionRepository = qrSessionRepository;
        this.qrScanRepository = qrScanRepository;
        this.classSessionRepository = classSessionRepository;
        this.assignmentRepository = assignmentRepository;
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.attendanceRepository = attendanceRepository;
        this.userRepository = userRepository;
        this.attendanceService = attendanceService;
    }

    @Transactional
    public QrSessionDto startQrSession(QrStartRequest req, UserPrincipal actor) {
        FacultyAssignment fa = assignmentRepository.findById(req.facultyAssignmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty assignment not found"));
        attendanceService.enforceFacultyAssignmentOwnership(fa, actor);

        Faculty faculty = facultyRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty profile not found"));

        ClassSession cs = new ClassSession();
        cs.setFacultyAssignment(fa);
        cs.setSessionDate(LocalDate.now());
        cs.setStartTime(LocalTime.now().withSecond(0).withNano(0));
        cs.setEndTime(cs.getStartTime().plusHours(1));
        cs.setTopic(req.topic() != null && !req.topic().isBlank() ? req.topic() : fa.getSubject().getName() + " (QR Live)");
        cs.setRoom(req.room() != null && !req.room().isBlank() ? req.room() : "Smart Room");
        cs.setSessionType(SessionType.QR);
        cs.setStatus(SessionStatus.OPEN);
        cs.setCreatedBy(faculty.getUser());
        cs = classSessionRepository.save(cs);

        int minutes = req.expiryMinutes() != null && req.expiryMinutes() > 0 ? req.expiryMinutes() : 10;
        String token = "SA-QR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();

        QrSession qr = new QrSession();
        qr.setClassSession(cs);
        qr.setToken(token);
        qr.setCreatedByFaculty(faculty);
        qr.setExpiresAt(LocalDateTime.now().plusMinutes(minutes));
        qr.setActive(true);
        qr.setScanCount(0);
        qr = qrSessionRepository.save(qr);

        return toDto(qr);
    }

    @Transactional(readOnly = true)
    public QrSessionDto getQrSession(Long id, UserPrincipal actor) {
        QrSession qr = qrSessionRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "QR session not found"));
        attendanceService.enforceFacultyAssignmentOwnership(qr.getClassSession().getFacultyAssignment(), actor);
        return toDto(qr);
    }

    @Transactional(readOnly = true)
    public List<QrSessionDto> getFacultyQrSessions(UserPrincipal actor) {
        Faculty faculty = facultyRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty profile not found"));
        return qrSessionRepository.findByCreatedByFacultyIdOrderByCreatedAtDesc(faculty.getId())
                .stream().map(this::toDto).toList();
    }

    @Transactional
    public QrSessionDto closeQrSession(Long id, UserPrincipal actor) {
        QrSession qr = qrSessionRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "QR session not found"));
        attendanceService.enforceFacultyAssignmentOwnership(qr.getClassSession().getFacultyAssignment(), actor);

        qr.setActive(false);
        qr.setClosedAt(LocalDateTime.now());
        qrSessionRepository.save(qr);

        ClassSession cs = qr.getClassSession();
        cs.setStatus(SessionStatus.COMPLETED);
        classSessionRepository.save(cs);

        // Automatically mark unscanned enrolled students as ABSENT when closing QR session
        FacultyAssignment fa = cs.getFacultyAssignment();
        List<Student> enrolled = studentRepository.findByDepartmentIdAndCurrentSemesterIdAndCurrentSectionIdOrderByStudentIdAsc(
                fa.getDepartment().getId(), fa.getSemester().getId(), fa.getSection().getId());
        for (Student st : enrolled) {
            if (attendanceRepository.findByClassSessionIdAndStudentId(cs.getId(), st.getId()).isEmpty()) {
                Attendance absent = new Attendance();
                absent.setClassSession(cs);
                absent.setStudent(st);
                absent.setStatus(AttendanceStatus.ABSENT);
                absent.setMarkedBy(qr.getCreatedByFaculty().getUser());
                absent.setRemarks("Did not scan QR before session close");
                attendanceRepository.save(absent);
            }
        }
        return toDto(qr);
    }

    @Transactional
    public Map<String, Object> scanQr(QrScanRequest req, UserPrincipal studentPrincipal, HttpServletRequest httpRequest) {
        QrSession qr = qrSessionRepository.findByToken(req.token().trim())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Invalid QR attendance token"));

        if (!qr.isActive() || qr.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "This QR attendance session has expired or is closed");
        }

        Student student = studentRepository.findByUserId(studentPrincipal.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student profile not found"));

        FacultyAssignment fa = qr.getClassSession().getFacultyAssignment();
        if (!student.getDepartment().getId().equals(fa.getDepartment().getId())
                || !student.getCurrentSemester().getId().equals(fa.getSemester().getId())
                || !student.getCurrentSection().getId().equals(fa.getSection().getId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "You are not enrolled in this class section");
        }

        if (qrScanRepository.existsByQrSessionIdAndStudentId(qr.getId(), student.getId())) {
            throw new AppException(HttpStatus.CONFLICT, "Duplicate scan blocked: Your attendance for this session is already recorded");
        }

        QrAttendanceScan scan = new QrAttendanceScan();
        scan.setQrSession(qr);
        scan.setStudent(student);
        scan.setIpAddress(httpRequest != null ? httpRequest.getRemoteAddr() : "127.0.0.1");
        scan.setUserAgent(httpRequest != null ? httpRequest.getHeader("User-Agent") : "web");
        scan.setStatus("RECORDED");
        qrScanRepository.save(scan);

        qr.setScanCount(qr.getScanCount() + 1);
        qrSessionRepository.save(qr);

        User marker = userRepository.findById(qr.getCreatedByFaculty().getUser().getId()).orElse(null);
        Attendance att = attendanceRepository.findByClassSessionIdAndStudentId(qr.getClassSession().getId(), student.getId())
                .orElseGet(Attendance::new);
        att.setClassSession(qr.getClassSession());
        att.setStudent(student);
        att.setStatus(AttendanceStatus.PRESENT);
        att.setMarkedBy(marker);
        att.setRemarks("Marked via QR Scan");
        attendanceRepository.save(att);

        return Map.of(
                "success", true,
                "message", "Attendance marked PRESENT for " + fa.getSubject().getName(),
                "subjectName", fa.getSubject().getName(),
                "scannedAt", scan.getScannedAt()
        );
    }

    private QrSessionDto toDto(QrSession qr) {
        ClassSession cs = qr.getClassSession();
        FacultyAssignment fa = cs.getFacultyAssignment();
        List<QrScanItemDto> scans = qrScanRepository.findByQrSessionIdOrderByScannedAtDesc(qr.getId())
                .stream()
                .map(s -> new QrScanItemDto(s.getId(), s.getStudent().getStudentId(),
                        s.getStudent().getFullName(), s.getScannedAt(), s.getIpAddress()))
                .toList();
        return new QrSessionDto(
                qr.getId(), cs.getId(), qr.getToken(), generateQrPngBase64(qr.getToken()),
                fa.getSubject().getSubjectCode(), fa.getSubject().getName(),
                fa.getDepartment().getCode(), fa.getSemester().getSemesterNumber(), fa.getSection().getName(),
                qr.getExpiresAt(), qr.isActive() && qr.getExpiresAt().isAfter(LocalDateTime.now()),
                qr.getScanCount(), scans
        );
    }

    private String generateQrPngBase64(String content) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, 280, 280);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception ex) {
            return "";
        }
    }
}
