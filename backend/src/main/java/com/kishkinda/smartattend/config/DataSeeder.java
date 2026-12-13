package com.kishkinda.smartattend.config;

import com.kishkinda.smartattend.entity.Enums.AccountAuditAction;
import com.kishkinda.smartattend.entity.Enums.AccountStatus;
import com.kishkinda.smartattend.entity.Enums.EmailDeliveryStatus;
import com.kishkinda.smartattend.entity.Enums.Role;
import com.kishkinda.smartattend.entity.SystemSetting;
import com.kishkinda.smartattend.entity.User;
import com.kishkinda.smartattend.repository.SystemSettingRepository;
import com.kishkinda.smartattend.repository.UserRepository;
import com.kishkinda.smartattend.service.AdminService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final SystemSettingRepository settingRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminService adminService;
    private final String initialAdminEmail;
    private final String initialAdminPassword;
    private final String defaultSubdomain;

    public DataSeeder(
            UserRepository userRepository,
            SystemSettingRepository settingRepository,
            PasswordEncoder passwordEncoder,
            AdminService adminService,
            @Value("${app.admin.initial-email:dvnsabhiram071@gmail.com}") String initialAdminEmail,
            @Value("${app.admin.initial-password:}") String initialAdminPassword,
            @Value("${app.institution.default-subdomain:kishkindauniversity}") String defaultSubdomain) {
        this.userRepository = userRepository;
        this.settingRepository = settingRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminService = adminService;
        this.initialAdminEmail = initialAdminEmail != null ? initialAdminEmail.trim().toLowerCase() : "dvnsabhiram071@gmail.com";
        this.initialAdminPassword = initialAdminPassword;
        this.defaultSubdomain = defaultSubdomain;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedDefaultSettings();
        initializeAdminOnce();
    }

    private void seedDefaultSettings() {
        saveSettingIfMissing("INSTITUTION_NAME", "Kishkinda University, Ballari", "Official institution name");
        saveSettingIfMissing("ATTENDANCE_THRESHOLD", "75", "Minimum required attendance percentage");
        saveSettingIfMissing("QR_DEFAULT_EXPIRY_MINUTES", "10", "Default expiry for QR attendance sessions");
        saveSettingIfMissing("SMTP_SENDER_NAME", "SMART ATTEND - Kishkinda University", "Display name for outgoing emails");
    }

    private void saveSettingIfMissing(String key, String value, String desc) {
        if (settingRepository.findBySettingKey(key).isEmpty()) {
            SystemSetting s = new SystemSetting();
            s.setSettingKey(key);
            s.setSettingValue(value);
            s.setDescription(desc);
            s.setUpdatedBy("SYSTEM");
            settingRepository.save(s);
        }
    }

    private void initializeAdminOnce() {
        if (userRepository.countByRole(Role.ADMIN) > 0) {
            return;
        }
        if (!StringUtils.hasText(initialAdminPassword)) {
            log.warn("No Admin account exists yet and INITIAL_ADMIN_PASSWORD is not configured. Set INITIAL_ADMIN_PASSWORD in backend environment to bootstrap the Administrator account ({}).", initialAdminEmail);
            return;
        }
        if (userRepository.existsByEmailIgnoreCase(initialAdminEmail)) {
            log.warn("Cannot bootstrap initial Admin because email {} is already registered to a non-admin account.", initialAdminEmail);
            return;
        }

        User admin = new User();
        admin.setUserCode("ADMIN001");
        admin.setEmail(initialAdminEmail);
        admin.setPasswordHash(passwordEncoder.encode(initialAdminPassword));
        admin.setRole(Role.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        admin.setMustChangePassword(true);
        admin.setInstitutionSubdomain(defaultSubdomain);
        admin.setEmailDeliveryStatus(EmailDeliveryStatus.NOT_APPLICABLE);
        admin.setFullName("University Administrator");
        admin = userRepository.save(admin);

        adminService.recordAccountAudit(
                admin,
                AccountAuditAction.ADMIN_INITIALIZED,
                "SYSTEM",
                "Initial Administrator provisioned once via INITIAL_ADMIN_PASSWORD (mandatory password change required on first login)",
                EmailDeliveryStatus.NOT_APPLICABLE
        );
        log.info("Initialized primary Administrator account ({}) with mandatory first-login password change.", initialAdminEmail);
    }
}
