package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.User;
import com.kishkinda.smartattend.entity.Enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByUserCodeIgnoreCase(String userCode);
    Optional<User> findByMobileNumber(String mobileNumber);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUserCodeIgnoreCase(String userCode);
    boolean existsByMobileNumber(String mobileNumber);
    long countByRole(Role role);
}
