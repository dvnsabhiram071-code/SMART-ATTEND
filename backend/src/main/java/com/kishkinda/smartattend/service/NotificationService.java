package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.OperationsDtos.NotificationDto;
import com.kishkinda.smartattend.dto.OperationsDtos.SendNotificationRequest;
import com.kishkinda.smartattend.entity.*;
import com.kishkinda.smartattend.entity.Enums.*;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.*;
import com.kishkinda.smartattend.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {
    private final NotificationRepository notificationRepository;
    private final DepartmentRepository departmentRepository;
    private final SectionRepository sectionRepository;
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            DepartmentRepository departmentRepository,
            SectionRepository sectionRepository,
            UserRepository userRepository,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository) {
        this.notificationRepository = notificationRepository;
        this.departmentRepository = departmentRepository;
        this.sectionRepository = sectionRepository;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
    }

    @Transactional
    public NotificationDto sendNotification(SendNotificationRequest req, UserPrincipal senderPrincipal) {
        User sender = userRepository.findById(senderPrincipal.getId()).orElse(null);
        Notification n = new Notification();
        n.setTitle(req.title().trim());
        n.setMessage(req.message().trim());
        n.setType(req.type() != null ? req.type() : NotificationType.ANNOUNCEMENT);
        n.setTargetAudience(req.targetAudience());
        if (req.targetDepartmentId() != null) {
            n.setTargetDepartment(departmentRepository.findById(req.targetDepartmentId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Department not found")));
        }
        if (req.targetSectionId() != null) {
            n.setTargetSection(sectionRepository.findById(req.targetSectionId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Section not found")));
        }
        if (req.recipientUserId() != null) {
            n.setRecipientUser(userRepository.findById(req.recipientUserId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Recipient user not found")));
        }
        n.setSenderUser(sender);
        return toDto(notificationRepository.save(n));
    }

    @Transactional
    public void sendDirectNotification(String title, String message, NotificationType type, User recipient, User sender) {
        Notification n = new Notification();
        n.setTitle(title);
        n.setMessage(message);
        n.setType(type);
        n.setTargetAudience(TargetAudience.USER);
        n.setRecipientUser(recipient);
        n.setSenderUser(sender);
        notificationRepository.save(n);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> getNotificationsForUser(UserPrincipal principal) {
        if (principal.getRole() == Role.ADMIN) {
            return notificationRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toDto).toList();
        }
        boolean isStudent = principal.getRole() == Role.STUDENT;
        boolean isFaculty = principal.getRole() == Role.FACULTY;
        Long deptId = null;
        Long secId = null;
        if (isStudent) {
            Student st = studentRepository.findByUserId(principal.getId()).orElse(null);
            if (st != null) {
                deptId = st.getDepartment().getId();
                secId = st.getCurrentSection().getId();
            }
        } else if (isFaculty) {
            Faculty fac = facultyRepository.findByUserId(principal.getId()).orElse(null);
            if (fac != null) {
                deptId = fac.getDepartment().getId();
            }
        }
        return notificationRepository.findForUser(principal.getId(), isStudent, isFaculty, deptId, secId)
                .stream().map(this::toDto).toList();
    }

    @Transactional
    public NotificationDto markAsRead(Long id, UserPrincipal principal) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (principal.getRole() != Role.ADMIN && n.getRecipientUser() != null
                && !n.getRecipientUser().getId().equals(principal.getId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Access denied: Cannot modify another user's notification");
        }
        n.setRead(true);
        return toDto(notificationRepository.save(n));
    }

    private NotificationDto toDto(Notification n) {
        return new NotificationDto(
                n.getId(), n.getTitle(), n.getMessage(), n.getType(), n.getTargetAudience(),
                n.getTargetDepartment() != null ? n.getTargetDepartment().getCode() : null,
                n.getTargetSection() != null ? n.getTargetSection().getName() : null,
                n.getSenderUser() != null ? n.getSenderUser().getFullName() : "System",
                n.isRead(), n.getCreatedAt()
        );
    }
}
