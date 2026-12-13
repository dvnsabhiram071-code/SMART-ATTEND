package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.PasswordReset;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PasswordResetRepository extends JpaRepository<PasswordReset, Long> {
    Optional<PasswordReset> findTopByEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    Optional<PasswordReset> findByResetToken(String resetToken);
}
