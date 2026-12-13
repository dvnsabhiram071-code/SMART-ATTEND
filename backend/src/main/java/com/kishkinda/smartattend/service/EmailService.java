package com.kishkinda.smartattend.service;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    public record EmailDeliveryResult(boolean delivered, String errorMessage) {}

    private final JavaMailSender mailSender;
    private final boolean mailEnabled;
    private final String mailHost;
    private final int mailPort;
    private final String mailUsername;
    private final String mailPassword;
    private final String fromAddress;
    private final String fromName;
    private final String portalBaseUrl;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.enabled:true}") boolean mailEnabled,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${spring.mail.port:587}") int mailPort,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword,
            @Value("${app.mail.from:}") String fromAddress,
            @Value("${app.mail.from-name:SMART ATTEND - Kishkinda University}") String fromName,
            @Value("${app.portal.base-url:http://localhost:5173}") String portalBaseUrl) {
        this.mailSender = mailSender;
        this.mailEnabled = mailEnabled;
        this.mailHost = mailHost != null ? mailHost.trim() : "";
        this.mailPort = mailPort;
        this.mailUsername = mailUsername != null ? mailUsername.trim() : "";
        this.mailPassword = mailPassword != null ? mailPassword.trim() : "";
        this.fromAddress = StringUtils.hasText(fromAddress) ? fromAddress.trim() : this.mailUsername;
        this.fromName = StringUtils.hasText(fromName) ? fromName.trim() : "SMART ATTEND";
        this.portalBaseUrl = portalBaseUrl != null ? portalBaseUrl.replaceAll("/+$", "") : "http://localhost:5173";
    }

    public boolean isSmtpConfigured() {
        return mailEnabled
                && StringUtils.hasText(mailHost)
                && mailPort > 0
                && StringUtils.hasText(mailUsername)
                && StringUtils.hasText(mailPassword)
                && StringUtils.hasText(fromAddress);
    }

    public EmailDeliveryResult testSmtpConnection() {
        if (!isSmtpConfigured()) {
            return new EmailDeliveryResult(false, "SMTP email delivery is disabled or incomplete on the server.");
        }
        try {
            if (mailSender instanceof JavaMailSenderImpl impl) {
                impl.testConnection();
            }
            return new EmailDeliveryResult(true, null);
        } catch (Exception ex) {
            String safeError = sanitizeSmtpError(ex);
            log.warn("SMTP connection test failed ({}:{}): {}", mailHost, mailPort, safeError);
            return new EmailDeliveryResult(false, safeError);
        }
    }

    public EmailDeliveryResult sendTestEmail(String toEmail, String triggeredBy) {
        String subject = "SMART ATTEND Email Configuration Test";
        String body = """
                Hello,

                This is a live SMTP verification email from SMART ATTEND (Kishkinda University, Ballari).

                Configuration Summary:
                - SMTP Host: %s
                - SMTP Port: %d
                - Transport: STARTTLS + Authenticated SMTP
                - Initiated By: %s
                - Timestamp: %s

                Your SMART ATTEND email delivery pipeline is active and ready to deliver student and faculty onboarding credentials.

                Regards,
                %s
                """.formatted(mailHost, mailPort, triggeredBy != null ? triggeredBy : "ADMIN", LocalDateTime.now(), fromName);
        return sendSynchronously(toEmail.trim(), subject, body);
    }

    public EmailDeliveryResult sendStudentCredentialsEmail(
            String toEmail,
            String studentName,
            String studentId,
            String departmentName,
            int semesterNumber,
            String sectionName,
            String temporaryPassword,
            String loginUrl) {
        String subject = "Welcome to SMART ATTEND – Your Student Account Details.";
        String targetLoginUrl = StringUtils.hasText(loginUrl) ? loginUrl : (portalBaseUrl + "/login");
        String body = """
                Dear %s,

                Your SMART ATTEND student account has been created for %s.

                Account Details:
                - Student Registration ID: %s
                - Registered Email: %s
                - Department: %s
                - Semester & Section: Semester %d - Section %s
                - Temporary Password: %s
                - University Login URL: %s

                Important Security Notice:
                1. This temporary password expires automatically after 24 hours.
                2. Sign in with your Registration ID, registered email, or registered mobile number and this temporary password.
                3. You will be required to set a new strong password immediately on your first login before accessing your Student Dashboard.

                Regards,
                %s
                """.formatted(
                studentName,
                fromName,
                studentId,
                toEmail,
                departmentName,
                semesterNumber,
                sectionName,
                temporaryPassword,
                targetLoginUrl,
                fromName
        );
        return sendSynchronously(toEmail, subject, body);
    }

    public EmailDeliveryResult sendFacultyCredentialsEmail(
            String toEmail,
            String facultyName,
            String facultyId,
            String departmentName,
            String designation,
            String temporaryPassword,
            String loginUrl) {
        String subject = "Welcome to SMART ATTEND – Your Faculty Account Details.";
        String targetLoginUrl = StringUtils.hasText(loginUrl) ? loginUrl : (portalBaseUrl + "/login");
        String body = """
                Dear %s,

                Your SMART ATTEND faculty account has been created for %s.

                Account Details:
                - Faculty ID: %s
                - Registered Email: %s
                - Department: %s
                - Designation: %s
                - Temporary Password: %s
                - University Login URL: %s

                Important Security Notice:
                1. This temporary password expires automatically after 24 hours.
                2. Sign in with your Faculty ID, registered email, or registered mobile number and this temporary password.
                3. You will be required to set a new strong password immediately on your first login before accessing your Faculty Dashboard.

                Regards,
                %s
                """.formatted(
                facultyName,
                fromName,
                facultyId,
                toEmail,
                departmentName,
                designation,
                temporaryPassword,
                targetLoginUrl,
                fromName
        );
        return sendSynchronously(toEmail, subject, body);
    }

    public EmailDeliveryResult sendPasswordResetOtp(String toEmail, String fullName, String otp) {
        String subject = "SMART ATTEND - Password Reset OTP";
        String body = """
                Dear %s,

                Use the following OTP to reset your SMART ATTEND password:
                Reset OTP: %s (valid for 15 minutes)

                If you did not request a password reset, please contact your University Administrator immediately.

                Regards,
                %s
                """.formatted(fullName, otp, fromName);
        return sendSynchronously(toEmail, subject, body);
    }

    public EmailDeliveryResult sendLowAttendanceAlert(String toEmail, String studentName, String studentId, double percentage, double threshold) {
        String subject = "SMART ATTEND - Low Attendance Warning (" + String.format("%.1f", percentage) + "%)";
        String body = """
                Dear %s (%s),

                Your current overall attendance in SMART ATTEND is %.2f%%, which is below the university minimum requirement of %.0f%%.
                Please attend upcoming classes regularly and consult your faculty advisor if needed.

                Regards,
                Academic Office - %s
                """.formatted(studentName, studentId, percentage, threshold, fromName);
        return sendSynchronously(toEmail, subject, body);
    }

    private EmailDeliveryResult sendSynchronously(String to, String subject, String body) {
        if (!isSmtpConfigured()) {
            String reason = "SMTP email delivery is disabled or incomplete on the server.";
            log.warn("Email not delivered to {}: {}", to, reason);
            return new EmailDeliveryResult(false, reason);
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, false, "UTF-8");
            helper.setFrom(fromAddress, fromName);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, false);
            mailSender.send(mimeMessage);
            log.info("Email delivered successfully via SMTP to {} (subject='{}')", to, subject);
            return new EmailDeliveryResult(true, null);
        } catch (Exception ex) {
            String reason = sanitizeSmtpError(ex);
            log.error("SMTP email delivery failed for {}: {}", to, reason);
            return new EmailDeliveryResult(false, reason);
        }
    }

    private String sanitizeSmtpError(Exception ex) {
        if (ex instanceof MailAuthenticationException || ex.getCause() instanceof AuthenticationFailedException) {
            return "SMTP authentication failed. Check your mail username and App Password.";
        }
        String msg = ex.getMessage();
        if (!StringUtils.hasText(msg)) {
            return "SMTP delivery failed (" + ex.getClass().getSimpleName() + ").";
        }
        if (StringUtils.hasText(mailPassword)) {
            msg = msg.replace(mailPassword, "[REDACTED]");
        }
        if (StringUtils.hasText(mailUsername)) {
            msg = msg.replace(mailUsername, "[REDACTED]");
        }
        if (ex instanceof MessagingException && ex.getCause() != null) {
            msg = ex.getClass().getSimpleName() + ": " + msg;
        }
        return msg.length() > 300 ? msg.substring(0, 300) : msg;
    }
}
