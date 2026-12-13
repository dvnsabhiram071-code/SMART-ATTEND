package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.QrSession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface QrSessionRepository extends JpaRepository<QrSession, Long> {
    Optional<QrSession> findByToken(String token);
    Optional<QrSession> findByClassSessionId(Long classSessionId);
    List<QrSession> findByCreatedByFacultyIdOrderByCreatedAtDesc(Long facultyId);
}
