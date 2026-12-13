package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findAllByOrderByCreatedAtDesc();

    @Query("""
        SELECT n FROM Notification n
        WHERE n.recipientUser.id = :userId
           OR n.targetAudience = com.kishkinda.smartattend.entity.Enums$TargetAudience.ALL
           OR (:isStudent = true AND n.targetAudience = com.kishkinda.smartattend.entity.Enums$TargetAudience.ALL_STUDENTS)
           OR (:isFaculty = true AND n.targetAudience = com.kishkinda.smartattend.entity.Enums$TargetAudience.ALL_FACULTY)
           OR (:deptId IS NOT NULL AND n.targetAudience = com.kishkinda.smartattend.entity.Enums$TargetAudience.DEPARTMENT AND n.targetDepartment.id = :deptId)
           OR (:secId IS NOT NULL AND n.targetAudience = com.kishkinda.smartattend.entity.Enums$TargetAudience.SECTION AND n.targetSection.id = :secId)
        ORDER BY n.createdAt DESC
        """)
    List<Notification> findForUser(
            @Param("userId") Long userId,
            @Param("isStudent") boolean isStudent,
            @Param("isFaculty") boolean isFaculty,
            @Param("deptId") Long deptId,
            @Param("secId") Long secId);
}
