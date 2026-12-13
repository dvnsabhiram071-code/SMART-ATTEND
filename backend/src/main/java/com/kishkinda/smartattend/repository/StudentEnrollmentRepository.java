package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.StudentEnrollment;
import com.kishkinda.smartattend.entity.Enums.EnrollmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StudentEnrollmentRepository extends JpaRepository<StudentEnrollment, Long> {
    List<StudentEnrollment> findByStudentIdOrderByEnrolledAtDesc(Long studentId);
    Optional<StudentEnrollment> findFirstByStudentIdAndStatusOrderByEnrolledAtDesc(Long studentId, EnrollmentStatus status);
    List<StudentEnrollment> findByDepartmentIdAndSemesterIdAndSectionIdAndStatus(
            Long departmentId, Long semesterId, Long sectionId, EnrollmentStatus status);
}
