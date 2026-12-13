package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.AccountAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AccountAuditLogRepository extends JpaRepository<AccountAuditLog, Long> {
    List<AccountAuditLog> findTop100ByOrderByCreatedAtDesc();
}
