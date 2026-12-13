package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.Subject;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SubjectRepository extends JpaRepository<Subject, Long> {
    Optional<Subject> findBySubjectCodeIgnoreCase(String subjectCode);
    boolean existsBySubjectCodeIgnoreCase(String subjectCode);
    List<Subject> findByDepartmentIdAndSemesterId(Long departmentId, Long semesterId);
    List<Subject> findByDepartmentId(Long departmentId);
}
