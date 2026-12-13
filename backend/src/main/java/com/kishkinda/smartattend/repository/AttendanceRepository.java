package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.Attendance;
import com.kishkinda.smartattend.entity.Enums.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {
    Optional<Attendance> findByClassSessionIdAndStudentId(Long classSessionId, Long studentId);
    List<Attendance> findByClassSessionId(Long classSessionId);
    List<Attendance> findByStudentIdOrderByClassSessionSessionDateDescClassSessionStartTimeDesc(Long studentId);
    List<Attendance> findByStudentIdAndClassSessionSessionDateBetween(Long studentId, LocalDate start, LocalDate end);
    List<Attendance> findByClassSessionSessionDate(LocalDate date);
    List<Attendance> findByClassSessionSessionDateBetween(LocalDate start, LocalDate end);
    long countByClassSessionSessionDateAndStatus(LocalDate date, AttendanceStatus status);

    @Query("""
        SELECT a FROM Attendance a
        JOIN a.classSession cs
        JOIN cs.facultyAssignment fa
        WHERE (:deptId IS NULL OR fa.department.id = :deptId)
          AND (:semId IS NULL OR fa.semester.id = :semId)
          AND (:secId IS NULL OR fa.section.id = :secId)
          AND (:subId IS NULL OR fa.subject.id = :subId)
          AND (:facId IS NULL OR fa.faculty.id = :facId)
          AND (:stuId IS NULL OR a.student.id = :stuId)
          AND (:startDate IS NULL OR cs.sessionDate >= :startDate)
          AND (:endDate IS NULL OR cs.sessionDate <= :endDate)
        ORDER BY cs.sessionDate DESC, cs.startTime DESC
        """)
    List<Attendance> findFiltered(
            @Param("deptId") Long deptId,
            @Param("semId") Long semId,
            @Param("secId") Long secId,
            @Param("subId") Long subId,
            @Param("facId") Long facId,
            @Param("stuId") Long stuId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
