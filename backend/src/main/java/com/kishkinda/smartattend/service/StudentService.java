package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.PeopleDtos.*;
import com.kishkinda.smartattend.entity.*;
import com.kishkinda.smartattend.entity.Enums.*;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.*;
import com.kishkinda.smartattend.security.TemporaryPasswordGenerator;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class StudentService {
    private static final int TEMP_PASSWORD_TTL_HOURS = 24;

    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final AcademicYearRepository academicYearRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final AttendanceRepository attendanceRepository;
    private final IDGenerationService idGenerationService;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final EmailService emailService;
    private final AdminService adminService;
    private final String defaultSubdomain;
    private final String portalBaseUrl;

    public StudentService(
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            SemesterRepository semesterRepository,
            SectionRepository sectionRepository,
            AcademicYearRepository academicYearRepository,
            StudentEnrollmentRepository enrollmentRepository,
            AttendanceRepository attendanceRepository,
            IDGenerationService idGenerationService,
            PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator passwordGenerator,
            EmailService emailService,
            AdminService adminService,
            @Value("${app.institution.default-subdomain:kishkindauniversity}") String defaultSubdomain,
            @Value("${app.portal.base-url:http://localhost:5173}") String portalBaseUrl) {
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.academicYearRepository = academicYearRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.attendanceRepository = attendanceRepository;
        this.idGenerationService = idGenerationService;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.emailService = emailService;
        this.adminService = adminService;
        this.defaultSubdomain = defaultSubdomain;
        this.portalBaseUrl = portalBaseUrl != null ? portalBaseUrl.replaceAll("/+$", "") : "http://localhost:5173";
    }

    @Transactional(readOnly = true)
    public Page<StudentDto> searchStudents(Long departmentId, Long semesterId, Long sectionId, String search, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "studentId"));
        return studentRepository.searchStudents(departmentId, semesterId, sectionId, search, pageable)
                .map(this::toDtoWithAttendance);
    }

    @Transactional(readOnly = true)
    public StudentDto getStudentById(Long id) {
        Student s = studentRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found"));
        return toDtoWithAttendance(s);
    }

    @Transactional(readOnly = true)
    public StudentDto getMyProfile(Long userId) {
        return toDtoWithAttendance(getStudentEntityByUserId(userId));
    }

    @Transactional(readOnly = true)
    public Student getStudentEntityByUserId(Long userId) {
        return studentRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student profile not found for user"));
    }

    @Transactional
    public StudentDto createStudent(CreateStudentRequest req, String actorUserCode) {
        String email = req.email().trim().toLowerCase();
        String mobile = normalizeMobile(req.mobileNumber());
        if (userRepository.existsByEmailIgnoreCase(email) || studentRepository.existsByEmailIgnoreCase(email)) {
            throw new AppException(HttpStatus.CONFLICT, "Email already registered: " + email);
        }
        if (userRepository.existsByMobileNumber(mobile) || studentRepository.existsByMobileNumber(mobile)
                || facultyRepository.existsByMobileNumber(mobile)) {
            throw new AppException(HttpStatus.CONFLICT, "Mobile number already registered: " + mobile);
        }

        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found"));
        Semester sem = semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found"));
        Section sec = sectionRepository.findById(req.sectionId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Section not found"));

        String studentCode = idGenerationService.generateStudentId(req.admissionYear(), dept.getCode());
        String tempPassword = passwordGenerator.generateTemporaryPassword();
        String subdomain = StringUtils.hasText(req.institutionSubdomain())
                ? req.institutionSubdomain().trim().toLowerCase()
                : defaultSubdomain;

        User user = new User();
        user.setUserCode(studentCode);
        user.setEmail(email);
        user.setMobileNumber(mobile);
        user.setInstitutionSubdomain(subdomain);
        user.setPasswordHash(passwordEncoder.encode(tempPassword));
        user.setRole(Role.STUDENT);
        user.setStatus(AccountStatus.PENDING_ACTIVATION);
        user.setMustChangePassword(true);
        user.setTempPasswordExpiresAt(LocalDateTime.now().plusHours(TEMP_PASSWORD_TTL_HOURS));
        user.setEmailDeliveryStatus(EmailDeliveryStatus.PENDING);
        user.setFullName(req.fullName().trim());
        user = userRepository.save(user);

        Student student = new Student();
        student.setUser(user);
        student.setStudentId(studentCode);
        student.setFullName(req.fullName().trim());
        student.setEmail(email);
        student.setMobileNumber(mobile);
        student.setGender(req.gender());
        student.setDateOfBirth(req.dateOfBirth());
        student.setAdmissionYear(req.admissionYear());
        student.setDepartment(dept);
        student.setCurrentSemester(sem);
        student.setCurrentSection(sec);
        student.setAddress(req.address());
        student = studentRepository.save(student);

        createEnrollmentRecord(student, dept, sem, sec, EnrollmentStatus.ACTIVE, "Initial enrollment upon admission");

        String loginUrl = portalBaseUrl + "/login";
        EmailService.EmailDeliveryResult mailResult = emailService.sendStudentCredentialsEmail(
                email,
                student.getFullName(),
                studentCode,
                dept.getName(),
                sem.getSemesterNumber(),
                sec.getName(),
                tempPassword,
                loginUrl
        );

        user.setEmailDeliveryStatus(mailResult.delivered() ? EmailDeliveryStatus.SENT : EmailDeliveryStatus.FAILED);
        user.setEmailDeliveryError(mailResult.errorMessage());
        userRepository.save(user);

        adminService.recordAccountAudit(
                user,
                AccountAuditAction.ACCOUNT_CREATED,
                actorUserCode,
                "Created student profile (" + dept.getCode() + " Sem " + sem.getSemesterNumber() + " Sec " + sec.getName() + ")",
                user.getEmailDeliveryStatus()
        );

        return toDtoWithAttendance(student);
    }

    @Transactional
    public StudentDto resendTemporaryPassword(Long id, String actorUserCode) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found"));
        User user = student.getUser();

        String newTempPassword = passwordGenerator.generateTemporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(newTempPassword));
        user.setMustChangePassword(true);
        user.setTempPasswordExpiresAt(LocalDateTime.now().plusHours(TEMP_PASSWORD_TTL_HOURS));
        if (user.getStatus() == AccountStatus.ACTIVE || user.getStatus() == AccountStatus.LOCKED) {
            user.setStatus(AccountStatus.PENDING_ACTIVATION);
        }

        EmailService.EmailDeliveryResult mailResult = emailService.sendStudentCredentialsEmail(
                user.getEmail(),
                student.getFullName(),
                student.getStudentId(),
                student.getDepartment().getName(),
                student.getCurrentSemester().getSemesterNumber(),
                student.getCurrentSection().getName(),
                newTempPassword,
                portalBaseUrl + "/login"
        );

        user.setEmailDeliveryStatus(mailResult.delivered() ? EmailDeliveryStatus.SENT : EmailDeliveryStatus.FAILED);
        user.setEmailDeliveryError(mailResult.errorMessage());
        userRepository.save(user);

        adminService.recordAccountAudit(
                user,
                AccountAuditAction.CREDENTIALS_RESENT,
                actorUserCode,
                "Generated and dispatched new 24h temporary password",
                user.getEmailDeliveryStatus()
        );

        return toDtoWithAttendance(student);
    }

    @Transactional
    public StudentDto updateStudent(Long id, UpdateStudentRequest req) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found"));
        String mobile = normalizeMobile(req.mobileNumber());
        if (!mobile.equals(student.getMobileNumber())
                && (userRepository.existsByMobileNumber(mobile) || studentRepository.existsByMobileNumber(mobile)
                || facultyRepository.existsByMobileNumber(mobile))) {
            throw new AppException(HttpStatus.CONFLICT, "Mobile number already registered: " + mobile);
        }
        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found"));
        Semester sem = semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found"));
        Section sec = sectionRepository.findById(req.sectionId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Section not found"));

        student.setFullName(req.fullName().trim());
        student.setMobileNumber(mobile);
        student.setGender(req.gender());
        student.setDateOfBirth(req.dateOfBirth());
        student.setDepartment(dept);
        student.setCurrentSemester(sem);
        student.setCurrentSection(sec);
        student.setAddress(req.address());
        student.getUser().setFullName(req.fullName().trim());
        student.getUser().setMobileNumber(mobile);
        userRepository.save(student.getUser());
        return toDtoWithAttendance(studentRepository.save(student));
    }

    @Transactional
    public StudentDto updateAccountStatus(Long id, AccountStatus status, String actorUserCode) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found"));
        User user = student.getUser();
        AccountStatus oldStatus = user.getStatus();
        user.setStatus(status);
        userRepository.save(user);
        adminService.recordAccountAudit(
                user,
                AccountAuditAction.STATUS_CHANGED,
                actorUserCode,
                "Status changed from " + oldStatus + " to " + status,
                user.getEmailDeliveryStatus()
        );
        return toDtoWithAttendance(student);
    }

    @Transactional
    public void deleteStudent(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found"));
        User user = student.getUser();
        studentRepository.delete(student);
        userRepository.delete(user);
    }

    @Transactional
    public StudentDto promoteStudent(Long studentDbId, PromoteStudentRequest req) {
        Student student = studentRepository.findById(studentDbId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found"));
        Semester targetSem = semesterRepository.findById(req.targetSemesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Target semester not found"));
        Section targetSec = sectionRepository.findById(req.targetSectionId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Target section not found"));

        enrollmentRepository.findFirstByStudentIdAndStatusOrderByEnrolledAtDesc(student.getId(), EnrollmentStatus.ACTIVE)
                .ifPresent(prev -> {
                    prev.setStatus(EnrollmentStatus.PROMOTED);
                    enrollmentRepository.save(prev);
                });

        student.setCurrentSemester(targetSem);
        student.setCurrentSection(targetSec);
        studentRepository.save(student);

        createEnrollmentRecord(student, student.getDepartment(), targetSem, targetSec, EnrollmentStatus.ACTIVE,
                req.notes() != null ? req.notes() : "Promoted to " + targetSem.getName());
        return toDtoWithAttendance(student);
    }

    @Transactional
    public StudentDto transferSection(Long studentDbId, TransferSectionRequest req) {
        Student student = studentRepository.findById(studentDbId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found"));
        Section targetSec = sectionRepository.findById(req.targetSectionId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Target section not found"));

        enrollmentRepository.findFirstByStudentIdAndStatusOrderByEnrolledAtDesc(student.getId(), EnrollmentStatus.ACTIVE)
                .ifPresent(prev -> {
                    prev.setStatus(EnrollmentStatus.TRANSFERRED);
                    enrollmentRepository.save(prev);
                });

        student.setCurrentSection(targetSec);
        studentRepository.save(student);

        createEnrollmentRecord(student, student.getDepartment(), student.getCurrentSemester(), targetSec, EnrollmentStatus.ACTIVE,
                req.notes() != null ? req.notes() : "Transferred to Section " + targetSec.getName());
        return toDtoWithAttendance(student);
    }

    @Transactional(readOnly = true)
    public List<StudentEnrollmentDto> getAllEnrollments(Long studentDbId) {
        List<StudentEnrollment> list = studentDbId != null
                ? enrollmentRepository.findByStudentIdOrderByEnrolledAtDesc(studentDbId)
                : enrollmentRepository.findAll();
        return list.stream().map(e -> new StudentEnrollmentDto(
                e.getId(),
                e.getStudent().getId(),
                e.getStudent().getStudentId(),
                e.getStudent().getFullName(),
                e.getDepartment().getId(),
                e.getDepartment().getCode(),
                e.getSemester().getId(),
                e.getSemester().getSemesterNumber(),
                e.getSection().getId(),
                e.getSection().getName(),
                e.getAcademicYear().getId(),
                e.getAcademicYear().getYearLabel(),
                e.getStatus(),
                e.getEnrolledAt(),
                e.getNotes()
        )).toList();
    }

    @Transactional
    public StudentEnrollmentDto enrollStudent(StudentEnrollmentRequest req) {
        Student student = studentRepository.findById(req.studentDbId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found"));
        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found"));
        Semester sem = semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found"));
        Section sec = sectionRepository.findById(req.sectionId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Section not found"));

        enrollmentRepository.findFirstByStudentIdAndStatusOrderByEnrolledAtDesc(student.getId(), EnrollmentStatus.ACTIVE)
                .ifPresent(prev -> {
                    prev.setStatus(EnrollmentStatus.COMPLETED);
                    enrollmentRepository.save(prev);
                });

        student.setDepartment(dept);
        student.setCurrentSemester(sem);
        student.setCurrentSection(sec);
        studentRepository.save(student);

        StudentEnrollment se = createEnrollmentRecord(student, dept, sem, sec, EnrollmentStatus.ACTIVE, req.notes());
        return new StudentEnrollmentDto(se.getId(), student.getId(), student.getStudentId(), student.getFullName(),
                dept.getId(), dept.getCode(), sem.getId(), sem.getSemesterNumber(), sec.getId(), sec.getName(),
                se.getAcademicYear().getId(), se.getAcademicYear().getYearLabel(), se.getStatus(), se.getEnrolledAt(), se.getNotes());
    }

    @Transactional
    public Map<String, Object> importStudentsFromExcel(MultipartFile file, String actorUserCode) {
        int imported = 0;
        List<String> errors = new ArrayList<>();
        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                String fullName = fmt.formatCellValue(row.getCell(0)).trim();
                String email = fmt.formatCellValue(row.getCell(1)).trim().toLowerCase();
                String mobile = fmt.formatCellValue(row.getCell(2)).trim();
                String genderStr = fmt.formatCellValue(row.getCell(3)).trim().toUpperCase();
                String yearStr = fmt.formatCellValue(row.getCell(4)).trim();
                String deptCode = fmt.formatCellValue(row.getCell(5)).trim().toUpperCase();
                String semStr = fmt.formatCellValue(row.getCell(6)).trim();
                String secName = fmt.formatCellValue(row.getCell(7)).trim().toUpperCase();
                String address = fmt.formatCellValue(row.getCell(8)).trim();
                if (fullName.isEmpty() || email.isEmpty() || mobile.isEmpty()) continue;
                try {
                    Department dept = departmentRepository.findByCodeIgnoreCase(deptCode)
                            .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Unknown department: " + deptCode));
                    int semNum = Integer.parseInt(semStr);
                    Semester sem = semesterRepository.findBySemesterNumber(semNum)
                            .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Unknown semester: " + semNum));
                    Section sec = sectionRepository.findByDepartmentIdAndSemesterIdAndNameIgnoreCase(dept.getId(), sem.getId(), secName)
                            .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Unknown section: " + secName));
                    Gender gender = genderStr.isEmpty() ? Gender.OTHER : Gender.valueOf(genderStr);
                    int admYear = yearStr.isEmpty() ? LocalDate.now().getYear() : Integer.parseInt(yearStr);
                    createStudent(new CreateStudentRequest(fullName, email, mobile,
                            gender, null, admYear, dept.getId(), sem.getId(), sec.getId(), address, defaultSubdomain), actorUserCode);
                    imported++;
                } catch (Exception ex) {
                    errors.add("Row " + (r + 1) + " (" + email + "): " + ex.getMessage());
                }
            }
        } catch (IOException ex) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Failed to read Excel file: " + ex.getMessage());
        }
        return Map.of("importedCount", imported, "errors", errors);
    }

    @Transactional(readOnly = true)
    public byte[] exportStudentsToExcel() {
        List<Student> students = studentRepository.findAll(Sort.by("studentId"));
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Students");
            String[] cols = {"Student ID", "Full Name", "Email", "Mobile", "Gender", "Admission Year", "Department", "Semester", "Section", "Status", "Email Delivery"};
            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);
            int r = 1;
            for (Student s : students) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(s.getStudentId());
                row.createCell(1).setCellValue(s.getFullName());
                row.createCell(2).setCellValue(s.getEmail());
                row.createCell(3).setCellValue(s.getMobileNumber());
                row.createCell(4).setCellValue(s.getGender().name());
                row.createCell(5).setCellValue(s.getAdmissionYear());
                row.createCell(6).setCellValue(s.getDepartment().getCode());
                row.createCell(7).setCellValue(s.getCurrentSemester().getSemesterNumber());
                row.createCell(8).setCellValue(s.getCurrentSection().getName());
                row.createCell(9).setCellValue(s.getUser().getStatus().name());
                row.createCell(10).setCellValue(s.getUser().getEmailDeliveryStatus() != null ? s.getUser().getEmailDeliveryStatus().name() : "N/A");
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to export Excel");
        }
    }

    private StudentEnrollment createEnrollmentRecord(Student s, Department d, Semester sem, Section sec, EnrollmentStatus status, String notes) {
        AcademicYear ay = academicYearRepository.findByActiveTrue()
                .orElseGet(() -> academicYearRepository.findAll().stream().findFirst()
                        .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "No academic year configured. Create an Academic Year first.")));
        StudentEnrollment se = new StudentEnrollment();
        se.setStudent(s);
        se.setDepartment(d);
        se.setSemester(sem);
        se.setSection(sec);
        se.setAcademicYear(ay);
        se.setStatus(status);
        se.setNotes(notes);
        return enrollmentRepository.save(se);
    }

    public StudentDto toDtoWithAttendance(Student s) {
        List<Attendance> recs = attendanceRepository.findByStudentIdOrderByClassSessionSessionDateDescClassSessionStartTimeDesc(s.getId());
        long total = recs.size();
        long present = recs.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
        double pct = total == 0 ? 0.0 : Math.round((present * 10000.0 / total)) / 100.0;
        User u = s.getUser();
        return new StudentDto(
                s.getId(),
                u.getId(),
                s.getStudentId(),
                s.getFullName(),
                s.getEmail(),
                s.getMobileNumber(),
                s.getGender(),
                s.getDateOfBirth(),
                s.getAdmissionYear(),
                s.getDepartment().getId(),
                s.getDepartment().getCode(),
                s.getDepartment().getName(),
                s.getCurrentSemester().getId(),
                s.getCurrentSemester().getSemesterNumber(),
                s.getCurrentSemester().getName(),
                s.getCurrentSection().getId(),
                s.getCurrentSection().getName(),
                s.getAddress(),
                u.getStatus(),
                u.isMustChangePassword(),
                u.getTempPasswordExpiresAt(),
                u.getEmailDeliveryStatus(),
                u.getEmailDeliveryError(),
                pct,
                s.getCreatedAt()
        );
    }

    private String normalizeMobile(String raw) {
        return raw == null ? "" : raw.trim().replaceAll("\\s+", "");
    }
}
