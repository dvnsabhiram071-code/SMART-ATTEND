package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.QrAttendanceScan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QrAttendanceScanRepository extends JpaRepository<QrAttendanceScan, Long> {
    boolean existsByQrSessionIdAndStudentId(Long qrSessionId, Long studentId);
    List<QrAttendanceScan> findByQrSessionIdOrderByScannedAtDesc(Long qrSessionId);
}
