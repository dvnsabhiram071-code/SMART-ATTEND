package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.OperationsDtos.AccountAuditDto;
import com.kishkinda.smartattend.dto.OperationsDtos.LoginHistoryDto;
import com.kishkinda.smartattend.dto.OperationsDtos.SystemSettingDto;
import com.kishkinda.smartattend.entity.AccountAuditLog;
import com.kishkinda.smartattend.entity.Enums.AccountAuditAction;
import com.kishkinda.smartattend.entity.Enums.EmailDeliveryStatus;
import com.kishkinda.smartattend.entity.SystemSetting;
import com.kishkinda.smartattend.entity.User;
import com.kishkinda.smartattend.repository.*;
import com.kishkinda.smartattend.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class AdminService {
    private final LoginHistoryRepository loginHistoryRepository;
    private final AccountAuditLogRepository accountAuditLogRepository;
    private final SystemSettingRepository settingRepository;
    private final DepartmentRepository departmentRepository;
    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;
    private final AttendanceRepository attendanceRepository;

    public AdminService(
            LoginHistoryRepository loginHistoryRepository,
            AccountAuditLogRepository accountAuditLogRepository,
            SystemSettingRepository settingRepository,
            DepartmentRepository departmentRepository,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            AttendanceRepository attendanceRepository) {
        this.loginHistoryRepository = loginHistoryRepository;
        this.accountAuditLogRepository = accountAuditLogRepository;
        this.settingRepository = settingRepository;
        this.departmentRepository = departmentRepository;
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.attendanceRepository = attendanceRepository;
    }

    @Transactional
    public void recordAccountAudit(
            User targetUser,
            AccountAuditAction action,
            String actorUserCode,
            String details,
            EmailDeliveryStatus emailDeliveryStatus) {
        AccountAuditLog entry = new AccountAuditLog();
        entry.setTargetUser(targetUser);
        entry.setTargetUserCode(targetUser.getUserCode());
        entry.setTargetEmail(targetUser.getEmail());
        entry.setTargetRole(targetUser.getRole().name());
        entry.setAction(action);
        entry.setActorUserCode(actorUserCode != null ? actorUserCode : "SYSTEM");
        entry.setDetails(details);
        entry.setEmailDeliveryStatus(emailDeliveryStatus);
        accountAuditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<LoginHistoryDto> getLoginHistory() {
        return loginHistoryRepository.findTop100ByOrderByLoginAtDesc().stream().map(lh -> new LoginHistoryDto(
                lh.getId(),
                lh.getUser() != null ? lh.getUser().getUserCode() : null,
                lh.getUser() != null ? lh.getUser().getFullName() : null,
                lh.getIdentifierUsed(),
                lh.getRole(),
                lh.getIpAddress(),
                lh.isSuccess(),
                lh.getFailureReason(),
                lh.getLoginAt()
        )).toList();
    }

    @Transactional(readOnly = true)
    public List<AccountAuditDto> getAccountAuditLogs() {
        return accountAuditLogRepository.findTop100ByOrderByCreatedAtDesc().stream().map(a -> new AccountAuditDto(
                a.getId(),
                a.getTargetUserCode(),
                a.getTargetEmail(),
                a.getTargetRole(),
                a.getAction(),
                a.getActorUserCode(),
                a.getDetails(),
                a.getEmailDeliveryStatus(),
                a.getCreatedAt()
        )).toList();
    }

    @Transactional(readOnly = true)
    public List<SystemSettingDto> getAllSettings() {
        return settingRepository.findAll().stream().map(s -> new SystemSettingDto(
                s.getSettingKey(), s.getSettingValue(), s.getDescription(), s.getUpdatedBy(), s.getUpdatedAt()
        )).toList();
    }

    @Transactional
    public List<SystemSettingDto> updateSettings(Map<String, String> settings, UserPrincipal actor) {
        for (Map.Entry<String, String> e : settings.entrySet()) {
            SystemSetting s = settingRepository.findBySettingKey(e.getKey()).orElseGet(SystemSetting::new);
            s.setSettingKey(e.getKey());
            s.setSettingValue(e.getValue());
            s.setUpdatedBy(actor.getUserCode());
            settingRepository.save(s);
        }
        return getAllSettings();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> generateBackupSummary() {
        Map<String, Object> backup = new LinkedHashMap<>();
        backup.put("institution", "Kishkinda University, Ballari");
        backup.put("exportedAt", LocalDateTime.now().toString());
        backup.put("departmentsCount", departmentRepository.count());
        backup.put("studentsCount", studentRepository.count());
        backup.put("facultyCount", facultyRepository.count());
        backup.put("attendanceRecordsCount", attendanceRepository.count());
        backup.put("settings", getAllSettings());
        return backup;
    }
}
