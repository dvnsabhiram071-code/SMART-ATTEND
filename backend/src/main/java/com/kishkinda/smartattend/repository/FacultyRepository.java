package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.Faculty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface FacultyRepository extends JpaRepository<Faculty, Long> {
    Optional<Faculty> findByFacultyIdIgnoreCase(String facultyId);
    Optional<Faculty> findByUserId(Long userId);
    Optional<Faculty> findByEmailIgnoreCase(String email);
    Optional<Faculty> findByMobileNumber(String mobileNumber);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByMobileNumber(String mobileNumber);

    @Query("""
        SELECT f FROM Faculty f
        WHERE (:deptId IS NULL OR f.department.id = :deptId)
          AND (:search IS NULL OR :search = ''
               OR LOWER(f.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(f.facultyId) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(f.email) LIKE LOWER(CONCAT('%', :search, '%')))
        """)
    Page<Faculty> searchFaculty(
            @Param("deptId") Long deptId,
            @Param("search") String search,
            Pageable pageable);
}
