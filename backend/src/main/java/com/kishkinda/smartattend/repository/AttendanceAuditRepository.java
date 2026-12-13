package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.AttendanceAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AttendanceAuditRepository extends JpaRepository<AttendanceAudit, Long> {
    List<AttendanceAudit> findAllByOrderByChangedAtDesc();
    List<AttendanceAudit> findByClassSessionIdOrderByChangedAtDesc(Long classSessionId);
}
