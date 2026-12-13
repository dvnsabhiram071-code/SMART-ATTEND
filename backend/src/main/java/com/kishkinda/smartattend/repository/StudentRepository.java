package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.Student;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByStudentIdIgnoreCase(String studentId);
    Optional<Student> findByUserId(Long userId);
    Optional<Student> findByEmailIgnoreCase(String email);
    Optional<Student> findByMobileNumber(String mobileNumber);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByMobileNumber(String mobileNumber);

    List<Student> findByDepartmentIdAndCurrentSemesterIdAndCurrentSectionIdOrderByStudentIdAsc(
            Long departmentId, Long semesterId, Long sectionId);

    long countByDepartmentId(Long departmentId);
    long countByCurrentSectionId(Long sectionId);

    @Query("""
        SELECT s FROM Student s
        WHERE (:deptId IS NULL OR s.department.id = :deptId)
          AND (:semId IS NULL OR s.currentSemester.id = :semId)
          AND (:secId IS NULL OR s.currentSection.id = :secId)
          AND (:search IS NULL OR :search = ''
               OR LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(s.studentId) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(s.email) LIKE LOWER(CONCAT('%', :search, '%')))
        """)
    Page<Student> searchStudents(
            @Param("deptId") Long deptId,
            @Param("semId") Long semId,
            @Param("secId") Long secId,
            @Param("search") String search,
            Pageable pageable);
}
