package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.AcademicDtos.*;
import com.kishkinda.smartattend.entity.*;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AcademicService {
    private final DepartmentRepository departmentRepository;
    private final AcademicYearRepository academicYearRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;

    public AcademicService(
            DepartmentRepository departmentRepository,
            AcademicYearRepository academicYearRepository,
            SemesterRepository semesterRepository,
            SectionRepository sectionRepository,
            SubjectRepository subjectRepository) {
        this.departmentRepository = departmentRepository;
        this.academicYearRepository = academicYearRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
    }

    // --- Departments ---
    @Transactional(readOnly = true)
    public List<DepartmentDto> getAllDepartments() {
        return departmentRepository.findAll().stream().map(this::toDeptDto).toList();
    }

    @Transactional
    public DepartmentDto createDepartment(DepartmentRequest req) {
        String code = validateAndNormalizeDepartmentCode(req.code());
        if (departmentRepository.existsByCodeIgnoreCase(code)) {
            throw new AppException(HttpStatus.CONFLICT, "Department code already exists: " + code);
        }
        Department d = new Department();
        d.setCode(code);
        d.setName(req.name().trim());
        d.setDescription(req.description());
        d.setHeadName(req.headName());
        d.setActive(req.active() == null || req.active());
        return toDeptDto(departmentRepository.save(d));
    }

    @Transactional
    public DepartmentDto updateDepartment(Long id, DepartmentRequest req) {
        Department d = departmentRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found"));
        String code = validateAndNormalizeDepartmentCode(req.code());
        if (!code.equalsIgnoreCase(d.getCode()) && departmentRepository.existsByCodeIgnoreCase(code)) {
            throw new AppException(HttpStatus.CONFLICT, "Department code already exists: " + code);
        }
        d.setCode(code);
        d.setName(req.name().trim());
        d.setDescription(req.description());
        d.setHeadName(req.headName());
        if (req.active() != null) d.setActive(req.active());
        return toDeptDto(departmentRepository.save(d));
    }

    private String validateAndNormalizeDepartmentCode(String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase();
        if (!code.matches("^[A-Z]{2,10}$")) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Department Code must be 2 to 10 letters only (e.g., CSE, ECE, EEE, AIML), without admission year or numbers.");
        }
        return code;
    }

    @Transactional
    public void deleteDepartment(Long id) {
        if (!departmentRepository.existsById(id)) {
            throw new AppException(HttpStatus.NOT_FOUND, "Department not found");
        }
        departmentRepository.deleteById(id);
    }

    // --- Academic Years ---
    @Transactional(readOnly = true)
    public List<AcademicYearDto> getAllAcademicYears() {
        return academicYearRepository.findAll().stream().map(this::toAyDto).toList();
    }

    @Transactional
    public AcademicYearDto createAcademicYear(AcademicYearRequest req) {
        if (Boolean.TRUE.equals(req.active())) {
            deactivateAllAcademicYears();
        }
        AcademicYear ay = new AcademicYear();
        ay.setYearLabel(req.yearLabel().trim());
        ay.setStartDate(req.startDate());
        ay.setEndDate(req.endDate());
        ay.setActive(Boolean.TRUE.equals(req.active()));
        return toAyDto(academicYearRepository.save(ay));
    }

    @Transactional
    public AcademicYearDto updateAcademicYear(Long id, AcademicYearRequest req) {
        AcademicYear ay = academicYearRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Academic year not found"));
        if (Boolean.TRUE.equals(req.active())) {
            deactivateAllAcademicYears();
        }
        ay.setYearLabel(req.yearLabel().trim());
        ay.setStartDate(req.startDate());
        ay.setEndDate(req.endDate());
        if (req.active() != null) ay.setActive(req.active());
        return toAyDto(academicYearRepository.save(ay));
    }

    @Transactional
    public AcademicYearDto activateAcademicYear(Long id) {
        deactivateAllAcademicYears();
        AcademicYear ay = academicYearRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Academic year not found"));
        ay.setActive(true);
        return toAyDto(academicYearRepository.save(ay));
    }

    private void deactivateAllAcademicYears() {
        academicYearRepository.findAll().forEach(y -> {
            if (y.isActive()) {
                y.setActive(false);
                academicYearRepository.save(y);
            }
        });
    }

    // --- Semesters ---
    @Transactional(readOnly = true)
    public List<SemesterDto> getAllSemesters() {
        return semesterRepository.findAllByOrderBySemesterNumberAsc().stream().map(this::toSemDto).toList();
    }

    @Transactional
    public SemesterDto createSemester(SemesterRequest req) {
        if (semesterRepository.findBySemesterNumber(req.semesterNumber()).isPresent()) {
            throw new AppException(HttpStatus.CONFLICT, "Semester " + req.semesterNumber() + " already exists");
        }
        Semester s = new Semester();
        s.setSemesterNumber(req.semesterNumber());
        s.setName(req.name().trim());
        s.setActive(req.active() == null || req.active());
        return toSemDto(semesterRepository.save(s));
    }

    @Transactional
    public SemesterDto updateSemester(Long id, SemesterRequest req) {
        Semester s = semesterRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found"));
        s.setSemesterNumber(req.semesterNumber());
        s.setName(req.name().trim());
        if (req.active() != null) s.setActive(req.active());
        return toSemDto(semesterRepository.save(s));
    }

    // --- Sections ---
    @Transactional(readOnly = true)
    public List<SectionDto> getSections(Long departmentId, Long semesterId) {
        List<Section> list;
        if (departmentId != null && semesterId != null) {
            list = sectionRepository.findByDepartmentIdAndSemesterId(departmentId, semesterId);
        } else if (departmentId != null) {
            list = sectionRepository.findByDepartmentId(departmentId);
        } else {
            list = sectionRepository.findAll();
        }
        return list.stream().map(this::toSecDto).toList();
    }

    @Transactional
    public SectionDto createSection(SectionRequest req) {
        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found"));
        Semester sem = semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found"));
        String name = req.name().trim().toUpperCase();
        if (sectionRepository.findByDepartmentIdAndSemesterIdAndNameIgnoreCase(dept.getId(), sem.getId(), name).isPresent()) {
            throw new AppException(HttpStatus.CONFLICT, "Section " + name + " already exists for this department & semester");
        }
        Section sec = new Section();
        sec.setName(name);
        sec.setDepartment(dept);
        sec.setSemester(sem);
        sec.setCapacity(req.capacity() != null ? req.capacity() : 60);
        sec.setActive(req.active() == null || req.active());
        return toSecDto(sectionRepository.save(sec));
    }

    @Transactional
    public SectionDto updateSection(Long id, SectionRequest req) {
        Section sec = sectionRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Section not found"));
        sec.setName(req.name().trim().toUpperCase());
        sec.setDepartment(departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found")));
        sec.setSemester(semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found")));
        if (req.capacity() != null) sec.setCapacity(req.capacity());
        if (req.active() != null) sec.setActive(req.active());
        return toSecDto(sectionRepository.save(sec));
    }

    @Transactional
    public void deleteSection(Long id) {
        sectionRepository.deleteById(id);
    }

    // --- Subjects ---
    @Transactional(readOnly = true)
    public List<SubjectDto> getSubjects(Long departmentId, Long semesterId) {
        List<Subject> list;
        if (departmentId != null && semesterId != null) {
            list = subjectRepository.findByDepartmentIdAndSemesterId(departmentId, semesterId);
        } else if (departmentId != null) {
            list = subjectRepository.findByDepartmentId(departmentId);
        } else {
            list = subjectRepository.findAll();
        }
        return list.stream().map(this::toSubDto).toList();
    }

    @Transactional
    public SubjectDto createSubject(SubjectRequest req) {
        String code = req.subjectCode().trim().toUpperCase();
        if (subjectRepository.existsBySubjectCodeIgnoreCase(code)) {
            throw new AppException(HttpStatus.CONFLICT, "Subject code already exists: " + code);
        }
        Subject sub = new Subject();
        sub.setSubjectCode(code);
        sub.setName(req.name().trim());
        sub.setCredits(req.credits() != null ? req.credits() : 4);
        sub.setDepartment(departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found")));
        sub.setSemester(semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found")));
        sub.setDescription(req.description());
        sub.setActive(req.active() == null || req.active());
        return toSubDto(subjectRepository.save(sub));
    }

    @Transactional
    public SubjectDto updateSubject(Long id, SubjectRequest req) {
        Subject sub = subjectRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Subject not found"));
        sub.setSubjectCode(req.subjectCode().trim().toUpperCase());
        sub.setName(req.name().trim());
        if (req.credits() != null) sub.setCredits(req.credits());
        sub.setDepartment(departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found")));
        sub.setSemester(semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found")));
        sub.setDescription(req.description());
        if (req.active() != null) sub.setActive(req.active());
        return toSubDto(subjectRepository.save(sub));
    }

    @Transactional
    public void deleteSubject(Long id) {
        subjectRepository.deleteById(id);
    }

    private DepartmentDto toDeptDto(Department d) {
        return new DepartmentDto(d.getId(), d.getCode(), d.getName(), d.getDescription(), d.getHeadName(), d.isActive());
    }
    private AcademicYearDto toAyDto(AcademicYear y) {
        return new AcademicYearDto(y.getId(), y.getYearLabel(), y.getStartDate(), y.getEndDate(), y.isActive());
    }
    private SemesterDto toSemDto(Semester s) {
        return new SemesterDto(s.getId(), s.getSemesterNumber(), s.getName(), s.isActive());
    }
    private SectionDto toSecDto(Section s) {
        return new SectionDto(s.getId(), s.getName(), s.getDepartment().getId(), s.getDepartment().getCode(),
                s.getDepartment().getName(), s.getSemester().getId(), s.getSemester().getSemesterNumber(),
                s.getSemester().getName(), s.getCapacity(), s.isActive());
    }
    private SubjectDto toSubDto(Subject s) {
        return new SubjectDto(s.getId(), s.getSubjectCode(), s.getName(), s.getCredits(),
                s.getDepartment().getId(), s.getDepartment().getCode(), s.getDepartment().getName(),
                s.getSemester().getId(), s.getSemester().getSemesterNumber(), s.getDescription(), s.isActive());
    }
}
