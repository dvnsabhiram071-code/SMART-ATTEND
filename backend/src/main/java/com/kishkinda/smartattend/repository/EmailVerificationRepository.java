package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.EmailVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {
    Optional<EmailVerification> findTopByEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    Optional<EmailVerification> findByToken(String token);
}
