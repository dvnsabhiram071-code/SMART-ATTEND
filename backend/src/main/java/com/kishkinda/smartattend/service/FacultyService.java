package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.PeopleDtos.*;
import com.kishkinda.smartattend.entity.*;
import com.kishkinda.smartattend.entity.Enums.AccountAuditAction;
import com.kishkinda.smartattend.entity.Enums.AccountStatus;
import com.kishkinda.smartattend.entity.Enums.EmailDeliveryStatus;
import com.kishkinda.smartattend.entity.Enums.Role;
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
public class FacultyService {
    private static final int TEMP_PASSWORD_TTL_HOURS = 24;

    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final AcademicYearRepository academicYearRepository;
    private final FacultyAssignmentRepository assignmentRepository;
    private final IDGenerationService idGenerationService;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final EmailService emailService;
    private final AdminService adminService;
    private final String defaultSubdomain;
    private final String portalBaseUrl;

    public FacultyService(
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            SemesterRepository semesterRepository,
            SectionRepository sectionRepository,
            SubjectRepository subjectRepository,
            AcademicYearRepository academicYearRepository,
            FacultyAssignmentRepository assignmentRepository,
            IDGenerationService idGenerationService,
            PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator passwordGenerator,
            EmailService emailService,
            AdminService adminService,
            @Value("${app.institution.default-subdomain:kishkindauniversity}") String defaultSubdomain,
            @Value("${app.portal.base-url:http://localhost:5173}") String portalBaseUrl) {
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.academicYearRepository = academicYearRepository;
        this.assignmentRepository = assignmentRepository;
        this.idGenerationService = idGenerationService;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.emailService = emailService;
        this.adminService = adminService;
        this.defaultSubdomain = defaultSubdomain;
        this.portalBaseUrl = portalBaseUrl != null ? portalBaseUrl.replaceAll("/+$", "") : "http://localhost:5173";
    }

    @Transactional(readOnly = true)
    public Page<FacultyDto> searchFaculty(Long departmentId, String search, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "facultyId"));
        return facultyRepository.searchFaculty(departmentId, search, pageable).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public FacultyDto getFacultyById(Long id) {
        Faculty f = facultyRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty not found"));
        return toDto(f);
    }

    @Transactional(readOnly = true)
    public FacultyDto getMyProfile(Long userId) {
        return toDto(getFacultyEntityByUserId(userId));
    }

    @Transactional(readOnly = true)
    public Faculty getFacultyEntityByUserId(Long userId) {
        return facultyRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty profile not found"));
    }

    @Transactional
    public FacultyDto createFaculty(CreateFacultyRequest req, String actorUserCode) {
        String email = req.email().trim().toLowerCase();
        String mobile = normalizeMobile(req.mobileNumber());
        if (userRepository.existsByEmailIgnoreCase(email) || facultyRepository.existsByEmailIgnoreCase(email)) {
            throw new AppException(HttpStatus.CONFLICT, "Email already registered: " + email);
        }
        if (userRepository.existsByMobileNumber(mobile) || facultyRepository.existsByMobileNumber(mobile)
                || studentRepository.existsByMobileNumber(mobile)) {
            throw new AppException(HttpStatus.CONFLICT, "Mobile number already registered: " + mobile);
        }

        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found"));

        String facultyCode = idGenerationService.generateFacultyId();
        String tempPassword = passwordGenerator.generateTemporaryPassword();
        String subdomain = StringUtils.hasText(req.institutionSubdomain())
                ? req.institutionSubdomain().trim().toLowerCase()
                : defaultSubdomain;

        User user = new User();
        user.setUserCode(facultyCode);
        user.setEmail(email);
        user.setMobileNumber(mobile);
        user.setInstitutionSubdomain(subdomain);
        user.setPasswordHash(passwordEncoder.encode(tempPassword));
        user.setRole(Role.FACULTY);
        user.setStatus(AccountStatus.PENDING_ACTIVATION);
        user.setMustChangePassword(true);
        user.setTempPasswordExpiresAt(LocalDateTime.now().plusHours(TEMP_PASSWORD_TTL_HOURS));
        user.setEmailDeliveryStatus(EmailDeliveryStatus.PENDING);
        user.setFullName(req.fullName().trim());
        user = userRepository.save(user);

        Faculty faculty = new Faculty();
        faculty.setUser(user);
        faculty.setFacultyId(facultyCode);
        faculty.setFullName(req.fullName().trim());
        faculty.setEmail(email);
        faculty.setMobileNumber(mobile);
        faculty.setDepartment(dept);
        faculty.setDesignation(req.designation().trim());
        faculty.setQualification(req.qualification());
        faculty.setJoinedDate(req.joinedDate() != null ? req.joinedDate() : LocalDate.now());
        faculty = facultyRepository.save(faculty);

        EmailService.EmailDeliveryResult mailResult = emailService.sendFacultyCredentialsEmail(
                email,
                faculty.getFullName(),
                facultyCode,
                dept.getName(),
                faculty.getDesignation(),
                tempPassword,
                portalBaseUrl + "/login"
        );

        user.setEmailDeliveryStatus(mailResult.delivered() ? EmailDeliveryStatus.SENT : EmailDeliveryStatus.FAILED);
        user.setEmailDeliveryError(mailResult.errorMessage());
        userRepository.save(user);

        adminService.recordAccountAudit(
                user,
                AccountAuditAction.ACCOUNT_CREATED,
                actorUserCode,
                "Created faculty profile (" + dept.getCode() + " - " + faculty.getDesignation() + ")",
                user.getEmailDeliveryStatus()
        );

        return toDto(faculty);
    }

    @Transactional
    public FacultyDto resendTemporaryPassword(Long id, String actorUserCode) {
        Faculty faculty = facultyRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty not found"));
        User user = faculty.getUser();

        String newTempPassword = passwordGenerator.generateTemporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(newTempPassword));
        user.setMustChangePassword(true);
        user.setTempPasswordExpiresAt(LocalDateTime.now().plusHours(TEMP_PASSWORD_TTL_HOURS));
        if (user.getStatus() == AccountStatus.ACTIVE || user.getStatus() == AccountStatus.LOCKED) {
            user.setStatus(AccountStatus.PENDING_ACTIVATION);
        }

        EmailService.EmailDeliveryResult mailResult = emailService.sendFacultyCredentialsEmail(
                user.getEmail(),
                faculty.getFullName(),
                faculty.getFacultyId(),
                faculty.getDepartment().getName(),
                faculty.getDesignation(),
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

        return toDto(faculty);
    }

    @Transactional
    public FacultyDto updateFaculty(Long id, UpdateFacultyRequest req) {
        Faculty f = facultyRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty not found"));
        String mobile = normalizeMobile(req.mobileNumber());
        if (!mobile.equals(f.getMobileNumber())
                && (userRepository.existsByMobileNumber(mobile) || facultyRepository.existsByMobileNumber(mobile)
                || studentRepository.existsByMobileNumber(mobile))) {
            throw new AppException(HttpStatus.CONFLICT, "Mobile number already registered: " + mobile);
        }
        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found"));
        f.setFullName(req.fullName().trim());
        f.setMobileNumber(mobile);
        f.setDepartment(dept);
        f.setDesignation(req.designation().trim());
        f.setQualification(req.qualification());
        f.getUser().setFullName(req.fullName().trim());
        f.getUser().setMobileNumber(mobile);
        userRepository.save(f.getUser());
        return toDto(facultyRepository.save(f));
    }

    @Transactional
    public FacultyDto updateAccountStatus(Long id, AccountStatus status, String actorUserCode) {
        Faculty f = facultyRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty not found"));
        User user = f.getUser();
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
        return toDto(f);
    }

    @Transactional
    public Map<String, Object> importFacultyFromExcel(MultipartFile file, String actorUserCode) {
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
                String deptCode = fmt.formatCellValue(row.getCell(3)).trim().toUpperCase();
                String designation = fmt.formatCellValue(row.getCell(4)).trim();
                if (fullName.isEmpty() || email.isEmpty() || mobile.isEmpty()) continue;
                try {
                    Department dept = departmentRepository.findByCodeIgnoreCase(deptCode)
                            .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Unknown department: " + deptCode));
                    createFaculty(new CreateFacultyRequest(fullName, email,
                            mobile, dept.getId(),
                            designation.isEmpty() ? "Assistant Professor" : designation, null, LocalDate.now(), defaultSubdomain), actorUserCode);
                    imported++;
                } catch (Exception ex) {
                    errors.add("Row " + (r + 1) + ": " + ex.getMessage());
                }
            }
        } catch (IOException ex) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Failed to read Excel file");
        }
        return Map.of("importedCount", imported, "errors", errors);
    }

    @Transactional(readOnly = true)
    public byte[] exportFacultyToExcel() {
        List<Faculty> list = facultyRepository.findAll(Sort.by("facultyId"));
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Faculty");
            String[] cols = {"Faculty ID", "Full Name", "Email", "Mobile", "Department", "Designation", "Status", "Email Delivery"};
            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);
            int r = 1;
            for (Faculty f : list) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(f.getFacultyId());
                row.createCell(1).setCellValue(f.getFullName());
                row.createCell(2).setCellValue(f.getEmail());
                row.createCell(3).setCellValue(f.getMobileNumber());
                row.createCell(4).setCellValue(f.getDepartment().getCode());
                row.createCell(5).setCellValue(f.getDesignation());
                row.createCell(6).setCellValue(f.getUser().getStatus().name());
                row.createCell(7).setCellValue(f.getUser().getEmailDeliveryStatus() != null ? f.getUser().getEmailDeliveryStatus().name() : "N/A");
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to export Excel");
        }
    }

    @Transactional(readOnly = true)
    public List<FacultyAssignmentDto> getAllAssignments(Long facultyId) {
        List<FacultyAssignment> list = facultyId != null
                ? assignmentRepository.findByFacultyId(facultyId)
                : assignmentRepository.findAll();
        return list.stream().map(this::toAssignmentDto).toList();
    }

    @Transactional
    public FacultyAssignmentDto createAssignment(FacultyAssignmentRequest req) {
        Faculty faculty = facultyRepository.findById(req.facultyId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty not found"));
        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found"));
        Semester sem = semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found"));
        Section sec = sectionRepository.findById(req.sectionId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Section not found"));
        Subject sub = subjectRepository.findById(req.subjectId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Subject not found"));
        AcademicYear ay = req.academicYearId() != null
                ? academicYearRepository.findById(req.academicYearId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Academic year not found"))
                : academicYearRepository.findByActiveTrue()
                    .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "No active academic year"));

        if (assignmentRepository.existsByFacultyIdAndDepartmentIdAndSemesterIdAndSectionIdAndSubjectIdAndAcademicYearId(
                faculty.getId(), dept.getId(), sem.getId(), sec.getId(), sub.getId(), ay.getId())) {
            throw new AppException(HttpStatus.CONFLICT, "This faculty allocation already exists");
        }

        FacultyAssignment fa = new FacultyAssignment();
        fa.setFaculty(faculty);
        fa.setDepartment(dept);
        fa.setSemester(sem);
        fa.setSection(sec);
        fa.setSubject(sub);
        fa.setAcademicYear(ay);
        fa.setActive(true);
        return toAssignmentDto(assignmentRepository.save(fa));
    }

    @Transactional
    public void deleteAssignment(Long id) {
        assignmentRepository.deleteById(id);
    }

    public FacultyDto toDto(Faculty f) {
        int count = assignmentRepository.findByFacultyIdAndActiveTrue(f.getId()).size();
        User u = f.getUser();
        return new FacultyDto(
                f.getId(),
                u.getId(),
                f.getFacultyId(),
                f.getFullName(),
                f.getEmail(),
                f.getMobileNumber(),
                f.getDepartment().getId(),
                f.getDepartment().getCode(),
                f.getDepartment().getName(),
                f.getDesignation(),
                f.getQualification(),
                f.getJoinedDate(),
                u.getStatus(),
                u.isMustChangePassword(),
                u.getTempPasswordExpiresAt(),
                u.getEmailDeliveryStatus(),
                u.getEmailDeliveryError(),
                count,
                f.getCreatedAt()
        );
    }

    public FacultyAssignmentDto toAssignmentDto(FacultyAssignment fa) {
        return new FacultyAssignmentDto(
                fa.getId(),
                fa.getFaculty().getId(),
                fa.getFaculty().getFacultyId(),
                fa.getFaculty().getFullName(),
                fa.getDepartment().getId(),
                fa.getDepartment().getCode(),
                fa.getSemester().getId(),
                fa.getSemester().getSemesterNumber(),
                fa.getSection().getId(),
                fa.getSection().getName(),
                fa.getSubject().getId(),
                fa.getSubject().getSubjectCode(),
                fa.getSubject().getName(),
                fa.getAcademicYear().getId(),
                fa.getAcademicYear().getYearLabel(),
                fa.isActive(),
                fa.getAssignedAt()
        );
    }

    private String normalizeMobile(String raw) {
        return raw == null ? "" : raw.trim().replaceAll("\\s+", "");
    }
}
