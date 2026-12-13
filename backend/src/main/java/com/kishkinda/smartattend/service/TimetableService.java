package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.OperationsDtos.TimetableDto;
import com.kishkinda.smartattend.dto.OperationsDtos.TimetableRequest;
import com.kishkinda.smartattend.entity.*;
import com.kishkinda.smartattend.entity.Enums.DayOfWeekEnum;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.List;

@Service
public class TimetableService {
    private final TimetableRepository timetableRepository;
    private final DepartmentRepository departmentRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final FacultyRepository facultyRepository;
    private final AcademicYearRepository academicYearRepository;

    public TimetableService(
            TimetableRepository timetableRepository,
            DepartmentRepository departmentRepository,
            SemesterRepository semesterRepository,
            SectionRepository sectionRepository,
            SubjectRepository subjectRepository,
            FacultyRepository facultyRepository,
            AcademicYearRepository academicYearRepository) {
        this.timetableRepository = timetableRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.facultyRepository = facultyRepository;
        this.academicYearRepository = academicYearRepository;
    }

    @Transactional(readOnly = true)
    public List<TimetableDto> getTimetables(Long departmentId, Long semesterId, Long sectionId, Long facultyId) {
        List<Timetable> list;
        if (facultyId != null) {
            list = timetableRepository.findByFacultyIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(facultyId);
        } else if (departmentId != null && semesterId != null && sectionId != null) {
            list = timetableRepository.findByDepartmentIdAndSemesterIdAndSectionIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(
                    departmentId, semesterId, sectionId);
        } else {
            list = timetableRepository.findByActiveTrueOrderByDayOfWeekAscStartTimeAsc();
        }
        return list.stream().map(this::toDto).toList();
    }

    @Transactional
    public TimetableDto createTimetable(TimetableRequest req) {
        validateTimeRange(req.startTime(), req.endTime());
        checkConflicts(null, req);
        Timetable tt = new Timetable();
        applyRequest(tt, req);
        return toDto(timetableRepository.save(tt));
    }

    @Transactional
    public TimetableDto updateTimetable(Long id, TimetableRequest req) {
        Timetable tt = timetableRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Timetable slot not found"));
        validateTimeRange(req.startTime(), req.endTime());
        checkConflicts(id, req);
        applyRequest(tt, req);
        return toDto(timetableRepository.save(tt));
    }

    @Transactional
    public void deleteTimetable(Long id) {
        timetableRepository.deleteById(id);
    }

    private void validateTimeRange(LocalTime start, LocalTime end) {
        if (!end.isAfter(start)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "End time must be after start time");
        }
    }

    private void checkConflicts(Long excludeId, TimetableRequest req) {
        List<Timetable> daySlots = timetableRepository.findByDayOfWeekAndActiveTrue(req.dayOfWeek());
        for (Timetable existing : daySlots) {
            if (excludeId != null && existing.getId().equals(excludeId)) continue;
            boolean overlaps = req.startTime().isBefore(existing.getEndTime())
                    && req.endTime().isAfter(existing.getStartTime());
            if (!overlaps) continue;

            if (existing.getFaculty().getId().equals(req.facultyId())) {
                throw new AppException(HttpStatus.CONFLICT,
                        "Scheduling conflict: Faculty " + existing.getFaculty().getFullName()
                                + " is already scheduled on " + req.dayOfWeek() + " from "
                                + existing.getStartTime() + " to " + existing.getEndTime());
            }
            if (existing.getClassroom().equalsIgnoreCase(req.classroom().trim())) {
                throw new AppException(HttpStatus.CONFLICT,
                        "Scheduling conflict: Classroom " + req.classroom()
                                + " is already booked on " + req.dayOfWeek() + " from "
                                + existing.getStartTime() + " to " + existing.getEndTime());
            }
            if (existing.getDepartment().getId().equals(req.departmentId())
                    && existing.getSemester().getId().equals(req.semesterId())
                    && existing.getSection().getId().equals(req.sectionId())) {
                throw new AppException(HttpStatus.CONFLICT,
                        "Scheduling conflict: Section " + existing.getSection().getName()
                                + " already has " + existing.getSubject().getName()
                                + " during this time slot");
            }
        }
    }

    private void applyRequest(Timetable tt, TimetableRequest req) {
        tt.setDepartment(departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found")));
        tt.setSemester(semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Semester not found")));
        tt.setSection(sectionRepository.findById(req.sectionId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Section not found")));
        tt.setSubject(subjectRepository.findById(req.subjectId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Subject not found")));
        tt.setFaculty(facultyRepository.findById(req.facultyId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty not found")));
        AcademicYear ay = req.academicYearId() != null
                ? academicYearRepository.findById(req.academicYearId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Academic year not found"))
                : academicYearRepository.findByActiveTrue()
                    .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "No active academic year"));
        tt.setAcademicYear(ay);
        tt.setDayOfWeek(req.dayOfWeek());
        tt.setStartTime(req.startTime());
        tt.setEndTime(req.endTime());
        tt.setClassroom(req.classroom().trim());
        tt.setActive(true);
    }

    public TimetableDto toDto(Timetable t) {
        return new TimetableDto(
                t.getId(),
                t.getDepartment().getId(),
                t.getDepartment().getCode(),
                t.getSemester().getId(),
                t.getSemester().getSemesterNumber(),
                t.getSection().getId(),
                t.getSection().getName(),
                t.getSubject().getId(),
                t.getSubject().getSubjectCode(),
                t.getSubject().getName(),
                t.getFaculty().getId(),
                t.getFaculty().getFacultyId(),
                t.getFaculty().getFullName(),
                t.getAcademicYear().getId(),
                t.getDayOfWeek(),
                t.getStartTime(),
                t.getEndTime(),
                t.getClassroom(),
                t.isActive()
        );
    }
}
