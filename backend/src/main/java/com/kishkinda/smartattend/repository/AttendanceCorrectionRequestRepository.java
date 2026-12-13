package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.AttendanceCorrectionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AttendanceCorrectionRequestRepository extends JpaRepository<AttendanceCorrectionRequest, Long> {
    List<AttendanceCorrectionRequest> findAllByOrderByCreatedAtDesc();
}
