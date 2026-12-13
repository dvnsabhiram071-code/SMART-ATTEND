package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.LoginHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long> {
    List<LoginHistory> findTop100ByOrderByLoginAtDesc();
    List<LoginHistory> findTop20ByUserIdOrderByLoginAtDesc(Long userId);
}
