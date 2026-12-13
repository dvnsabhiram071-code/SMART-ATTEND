package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.ClassSession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface ClassSessionRepository extends JpaRepository<ClassSession, Long> {
    List<ClassSession> findByFacultyAssignmentFacultyIdOrderBySessionDateDescStartTimeDesc(Long facultyId);
    List<ClassSession> findByFacultyAssignmentIdOrderBySessionDateDescStartTimeDesc(Long assignmentId);
    List<ClassSession> findBySessionDateOrderByStartTimeAsc(LocalDate date);
    List<ClassSession> findBySessionDateBetweenOrderBySessionDateDescStartTimeDesc(LocalDate start, LocalDate end);
    long countByFacultyAssignmentFacultyIdAndSessionDate(Long facultyId, LocalDate date);
}
