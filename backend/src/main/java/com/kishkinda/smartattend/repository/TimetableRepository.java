package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.Timetable;
import com.kishkinda.smartattend.entity.Enums.DayOfWeekEnum;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TimetableRepository extends JpaRepository<Timetable, Long> {
    List<Timetable> findByActiveTrueOrderByDayOfWeekAscStartTimeAsc();
    List<Timetable> findByFacultyIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(Long facultyId);
    List<Timetable> findByDepartmentIdAndSemesterIdAndSectionIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(
            Long departmentId, Long semesterId, Long sectionId);
    List<Timetable> findByDayOfWeekAndActiveTrue(DayOfWeekEnum dayOfWeek);
}
