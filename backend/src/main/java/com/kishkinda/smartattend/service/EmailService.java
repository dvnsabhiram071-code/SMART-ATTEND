package com.kishkinda.smartattend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final String DEFAULT_RESEND_URL = "https://api.resend.com/emails";
    private static final Duration RESEND_REQUEST_TIMEOUT = Duration.ofSeconds(15);

    public record EmailDeliveryResult(boolean delivered, String errorMessage) {}

    public record HttpApiResponse(int statusCode, String body) {}

    @FunctionalInterface
    public interface ResendHttpTransport {
        HttpApiResponse postJson(String url, String bearerToken, String jsonBody) throws IOException, InterruptedException;
    }

    private final JavaMailSender mailSender;
    private final ObjectMapper objectMapper;
    private final ResendHttpTransport resendTransport;
    private final boolean mailEnabled;
    private final String mailProvider;
    private final String mailHost;
    private final int mailPort;
    private final String mailUsername;
    private final String mailPassword;
    private final String fromAddress;
    private final String fromName;
    private final String portalBaseUrl;
    private final String resendApiKey;
    private final String resendApiUrl;
    private final String resendFromAddress;
    private final String resendFromName;

    @Autowired
    public EmailService(
            JavaMailSender mailSender,
            ObjectMapper objectMapper,
            @Value("${app.mail.enabled:true}") boolean mailEnabled,
            @Value("${app.mail.provider:auto}") String mailProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${spring.mail.port:587}") int mailPort,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword,
            @Value("${app.mail.from:}") String fromAddress,
            @Value("${app.mail.from-name:SMART-ATTEND}") String fromName,
            @Value("${app.portal.base-url:http://localhost:5173}") String portalBaseUrl,
            @Value("${app.mail.resend.api-key:}") String resendApiKey,
            @Value("${app.mail.resend.api-url:https://api.resend.com/emails}") String resendApiUrl,
            @Value("${app.mail.resend.from:onboarding@resend.dev}") String resendFromAddress,
            @Value("${app.mail.resend.from-name:SMART-ATTEND}") String resendFromName) {
        this(
                mailSender,
                objectMapper != null ? objectMapper : new ObjectMapper(),
                defaultHttpTransport(),
                mailEnabled,
                mailProvider,
                mailHost,
                mailPort,
                mailUsername,
                mailPassword,
                fromAddress,
                fromName,
                portalBaseUrl,
                resendApiKey,
                resendApiUrl,
                resendFromAddress,
                resendFromName
        );
    }

    public EmailService(
            JavaMailSender mailSender,
            boolean mailEnabled,
            String mailHost,
            int mailPort,
            String mailUsername,
            String mailPassword,
            String fromAddress,
            String fromName,
            String portalBaseUrl) {
        this(
                mailSender,
                new ObjectMapper(),
                defaultHttpTransport(),
                mailEnabled,
                "smtp",
                mailHost,
                mailPort,
                mailUsername,
                mailPassword,
                fromAddress,
                fromName,
                portalBaseUrl,
                "",
                DEFAULT_RESEND_URL,
                "onboarding@resend.dev",
                "SMART-ATTEND"
        );
    }

    public EmailService(
            JavaMailSender mailSender,
            ObjectMapper objectMapper,
            ResendHttpTransport resendTransport,
            boolean mailEnabled,
            String mailProvider,
            String mailHost,
            int mailPort,
            String mailUsername,
            String mailPassword,
            String fromAddress,
            String fromName,
            String portalBaseUrl,
            String resendApiKey,
            String resendApiUrl,
            String resendFromAddress) {
        this(
                mailSender,
                objectMapper,
                resendTransport,
                mailEnabled,
                mailProvider,
                mailHost,
                mailPort,
                mailUsername,
                mailPassword,
                fromAddress,
                fromName,
                portalBaseUrl,
                resendApiKey,
                resendApiUrl,
                resendFromAddress,
                fromName
        );
    }

    public EmailService(
            JavaMailSender mailSender,
            ObjectMapper objectMapper,
            ResendHttpTransport resendTransport,
            boolean mailEnabled,
            String mailProvider,
            String mailHost,
            int mailPort,
            String mailUsername,
            String mailPassword,
            String fromAddress,
            String fromName,
            String portalBaseUrl,
            String resendApiKey,
            String resendApiUrl,
            String resendFromAddress,
            String resendFromName) {
        this.mailSender = mailSender;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.resendTransport = resendTransport != null ? resendTransport : defaultHttpTransport();
        this.mailEnabled = mailEnabled;
        this.mailProvider = StringUtils.hasText(mailProvider) ? mailProvider.trim().toLowerCase(Locale.ROOT) : "auto";
        this.mailHost = mailHost != null ? mailHost.trim() : "";
        this.mailPort = mailPort;
        this.mailUsername = mailUsername != null ? mailUsername.trim() : "";
        this.mailPassword = mailPassword != null ? mailPassword.trim() : "";
        this.fromAddress = StringUtils.hasText(fromAddress) ? fromAddress.trim() : this.mailUsername;
        this.fromName = StringUtils.hasText(fromName) ? fromName.trim() : "SMART-ATTEND";
        this.portalBaseUrl = portalBaseUrl != null ? portalBaseUrl.replaceAll("/+$", "") : "http://localhost:5173";
        this.resendApiKey = resendApiKey != null ? resendApiKey.trim() : "";
        this.resendApiUrl = StringUtils.hasText(resendApiUrl) ? resendApiUrl.trim() : DEFAULT_RESEND_URL;
        this.resendFromAddress = StringUtils.hasText(resendFromAddress) ? resendFromAddress.trim() : "onboarding@resend.dev";
        this.resendFromName = StringUtils.hasText(resendFromName) ? resendFromName.trim() : "SMART-ATTEND";
    }

    private static ResendHttpTransport defaultHttpTransport() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        return (url, bearerToken, jsonBody) -> {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(RESEND_REQUEST_TIMEOUT)
                    .header("Authorization", "Bearer " + bearerToken)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("User-Agent", "smart-attend-backend/1.0")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return new HttpApiResponse(response.statusCode(), response.body());
        };
    }

    public boolean isUsingResend() {
        if ("resend".equals(mailProvider)) {
            return true;
        }
        if ("smtp".equals(mailProvider)) {
            return false;
        }
        return StringUtils.hasText(resendApiKey);
    }

    public boolean isResendConfigured() {
        return mailEnabled
                && StringUtils.hasText(resendApiKey)
                && StringUtils.hasText(resendFromAddress)
                && resendApiUrl.startsWith("https://");
    }

    public boolean isSmtpConfigured() {
        return mailEnabled
                && StringUtils.hasText(mailHost)
                && mailPort > 0
                && StringUtils.hasText(mailUsername)
                && StringUtils.hasText(mailPassword)
                && StringUtils.hasText(fromAddress);
    }

    public boolean isEmailConfigured() {
        return isUsingResend() ? isResendConfigured() : isSmtpConfigured();
    }

    public EmailDeliveryResult testSmtpConnection() {
        if (!mailEnabled) {
            return new EmailDeliveryResult(false, "Email delivery is disabled on the server.");
        }
        if (isUsingResend()) {
            if (!StringUtils.hasText(resendApiKey)) {
                return new EmailDeliveryResult(false, "Resend API key is not configured (set RESEND_API_KEY).");
            }
            if (!StringUtils.hasText(resendFromAddress)) {
                return new EmailDeliveryResult(false, "Resend sender address is missing (set RESEND_FROM_EMAIL).");
            }
            if (!resendApiUrl.startsWith("https://")) {
                return new EmailDeliveryResult(false, "Resend API URL must use HTTPS.");
            }
            return new EmailDeliveryResult(true, null);
        }
        if (!isSmtpConfigured()) {
            return new EmailDeliveryResult(false, "SMTP email delivery is disabled or incomplete on the server.");
        }
        try {
            if (mailSender instanceof JavaMailSenderImpl impl) {
                impl.testConnection();
            }
            return new EmailDeliveryResult(true, null);
        } catch (Exception ex) {
            String safeError = sanitizeSecretErrors(ex.getMessage());
            log.warn("SMTP connection test failed ({}:{}): {}", mailHost, mailPort, safeError);
            return new EmailDeliveryResult(false, safeError);
        }
    }

    public EmailDeliveryResult sendTestEmail(String toEmail, String triggeredBy) {
        String subject = "SMART ATTEND Email Configuration Test";
        boolean usingResend = isUsingResend();
        String transportSummary = usingResend
                ? "- Transport: Resend HTTPS API (Port 443 TLS)\n- Sender: " + resendFromAddress
                : "- SMTP Host: " + mailHost + "\n- SMTP Port: " + mailPort + "\n- Transport: STARTTLS + Authenticated SMTP";
        String body = """
                Hello,

                This is a live email configuration verification from SMART ATTEND (Kishkinda University, Ballari).

                Configuration Summary:
                %s
                - Initiated By: %s
                - Timestamp: %s

                Your SMART ATTEND email delivery pipeline is active and ready to deliver student and faculty onboarding credentials.

                Regards,
                %s
                """.formatted(transportSummary, triggeredBy != null ? triggeredBy : "ADMIN", LocalDateTime.now(), fromName);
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
        if (!mailEnabled) {
            String reason = "Email delivery is disabled on the server.";
            log.warn("Email not delivered to {}: {}", to, reason);
            return new EmailDeliveryResult(false, reason);
        }

        // Single-provider dispatch per invocation avoids duplicate emails on transient errors.
        if (isUsingResend()) {
            return sendViaResendApi(to, subject, body);
        }
        return sendViaSmtp(to, subject, body);
    }

    private EmailDeliveryResult sendViaResendApi(String to, String subject, String body) {
        if (!StringUtils.hasText(resendApiKey)) {
            String reason = "Resend email API key is missing. Set RESEND_API_KEY in backend environment variables.";
            log.warn("Email not delivered via Resend to {}: {}", to, reason);
            return new EmailDeliveryResult(false, reason);
        }
        if (!StringUtils.hasText(resendFromAddress)) {
            String reason = "Verified sender email is missing. Set RESEND_FROM_EMAIL in backend environment variables.";
            log.warn("Email not delivered via Resend to {}: {}", to, reason);
            return new EmailDeliveryResult(false, reason);
        }
        if (!resendApiUrl.startsWith("https://")) {
            return new EmailDeliveryResult(false, "Resend API endpoint must use HTTPS.");
        }

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("from", formatSenderHeader(resendFromAddress, resendFromName));
            payload.put("to", List.of(to.trim()));
            payload.put("subject", subject);
            payload.put("text", body);

            String jsonBody = objectMapper.writeValueAsString(payload);
            HttpApiResponse response = resendTransport.postJson(resendApiUrl, resendApiKey, jsonBody);

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                String messageId = extractResendMessageId(response.body());
                if (!StringUtils.hasText(messageId)) {
                    log.error("Resend API returned HTTP {} for {} without a message id", response.statusCode(), to);
                    return new EmailDeliveryResult(false, "Email provider did not return a delivery confirmation ID.");
                }
                log.info("Email delivered via Resend HTTPS API to {} (messageId={}, subject='{}')", to, messageId, subject);
                return new EmailDeliveryResult(true, null);
            }

            String providerError = extractResendErrorMessage(response.statusCode(), response.body());
            log.error("Resend API delivery failed for {} (HTTP {}): {}", to, response.statusCode(), providerError);
            return new EmailDeliveryResult(false, providerError);
        } catch (HttpTimeoutException ex) {
            log.error("Resend API request timed out for {}: {}", to, ex.getMessage());
            return new EmailDeliveryResult(false, "Email API request timed out over HTTPS. Please retry.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new EmailDeliveryResult(false, "Email API request was interrupted.");
        } catch (Exception ex) {
            String safeError = sanitizeSecretErrors(ex.getMessage());
            log.error("Resend API delivery failed for {}: {}", to, safeError);
            return new EmailDeliveryResult(false, "Unable to deliver email via HTTPS API: " + safeError);
        }
    }

    private EmailDeliveryResult sendViaSmtp(String to, String subject, String body) {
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

    private String formatSenderHeader(String address, String displayName) {
        String cleanEmail = address.replaceAll("[<>\\r\\n]", "").trim();
        if (!StringUtils.hasText(displayName)) {
            return cleanEmail;
        }
        String cleanName = displayName.replaceAll("[\"<>\\r\\n]", "").trim();
        return cleanName.isEmpty() ? cleanEmail : cleanName + " <" + cleanEmail + ">";
    }

    private String extractResendMessageId(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return "";
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            return root.path("id").asText("").trim();
        } catch (Exception ex) {
            return "";
        }
    }

    private String extractResendErrorMessage(int statusCode, String responseBody) {
        String detail = "";
        if (StringUtils.hasText(responseBody)) {
            try {
                JsonNode root = objectMapper.readTree(responseBody);
                detail = root.path("message").asText("").trim();
            } catch (Exception ignored) {
                // Fall back to status-based diagnostic below
            }
        }
        String safeDetail = sanitizeSecretErrors(detail);
        if (statusCode == 401) {
            return "Email provider authentication failed (HTTP 401). Check RESEND_API_KEY.";
        }
        if (statusCode == 403 || statusCode == 422) {
            return StringUtils.hasText(safeDetail)
                    ? "Email provider rejected sender or recipient (HTTP " + statusCode + "): " + safeDetail
                    : "Email provider rejected sender or domain verification (HTTP " + statusCode + "). Verify your sending domain in Resend.";
        }
        if (statusCode == 429) {
            return "Email provider rate limit reached (HTTP 429). Please wait briefly and try again.";
        }
        return StringUtils.hasText(safeDetail)
                ? "Email provider returned HTTP " + statusCode + ": " + safeDetail
                : "Email provider returned HTTP " + statusCode + ".";
    }

    private String sanitizeSmtpError(Exception ex) {
        if (ex instanceof MailAuthenticationException || ex.getCause() instanceof AuthenticationFailedException) {
            return "SMTP authentication failed. Check your mail username and App Password.";
        }
        String msg = sanitizeSecretErrors(ex.getMessage());
        if (!StringUtils.hasText(msg)) {
            return "SMTP delivery failed (" + ex.getClass().getSimpleName() + ").";
        }
        if (ex instanceof MessagingException && ex.getCause() != null) {
            msg = ex.getClass().getSimpleName() + ": " + msg;
        }
        return msg.length() > 300 ? msg.substring(0, 300) : msg;
    }

    private String sanitizeSecretErrors(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "Email service error.";
        }
        String msg = raw;
        if (StringUtils.hasText(mailPassword)) {
            msg = msg.replace(mailPassword, "[REDACTED]");
        }
        if (StringUtils.hasText(mailUsername)) {
            msg = msg.replace(mailUsername, "[REDACTED]");
        }
        if (StringUtils.hasText(resendApiKey)) {
            msg = msg.replace(resendApiKey, "[REDACTED]");
        }
        msg = msg.replaceAll("re_[A-Za-z0-9_]{8,}", "[REDACTED]");
        return msg.length() > 300 ? msg.substring(0, 300) : msg;
    }
}
