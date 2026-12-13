package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.Section;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SectionRepository extends JpaRepository<Section, Long> {
    List<Section> findByDepartmentIdAndSemesterId(Long departmentId, Long semesterId);
    Optional<Section> findByDepartmentIdAndSemesterIdAndNameIgnoreCase(Long departmentId, Long semesterId, String name);
    List<Section> findByDepartmentId(Long departmentId);
}
