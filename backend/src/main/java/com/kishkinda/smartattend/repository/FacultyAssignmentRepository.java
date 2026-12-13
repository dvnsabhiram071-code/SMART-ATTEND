package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.FacultyAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface FacultyAssignmentRepository extends JpaRepository<FacultyAssignment, Long> {
    List<FacultyAssignment> findByFacultyIdAndActiveTrue(Long facultyId);
    List<FacultyAssignment> findByFacultyId(Long facultyId);
    List<FacultyAssignment> findByDepartmentIdAndSemesterIdAndSectionIdAndActiveTrue(
            Long departmentId, Long semesterId, Long sectionId);
    Optional<FacultyAssignment> findByIdAndFacultyId(Long id, Long facultyId);
    boolean existsByFacultyIdAndDepartmentIdAndSemesterIdAndSectionIdAndSubjectIdAndAcademicYearId(
            Long facultyId, Long departmentId, Long semesterId, Long sectionId, Long subjectId, Long academicYearId);
}
