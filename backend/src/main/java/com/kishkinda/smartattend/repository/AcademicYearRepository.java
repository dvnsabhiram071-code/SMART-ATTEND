package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.AcademicYear;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Long> {
    Optional<AcademicYear> findByActiveTrue();
    Optional<AcademicYear> findByYearLabel(String yearLabel);
}
