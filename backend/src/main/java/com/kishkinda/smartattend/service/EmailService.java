package com.kishkinda.smartattend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final String DEFAULT_GMAIL_TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String DEFAULT_GMAIL_SEND_URL = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";
    private static final String DEFAULT_RESEND_URL = "https://api.resend.com/emails";
    private static final Duration HTTP_REQUEST_TIMEOUT = Duration.ofSeconds(15);

    public record EmailDeliveryResult(boolean delivered, String errorMessage) {}

    public record HttpApiResponse(int statusCode, String body) {}

    @FunctionalInterface
    public interface HttpExchangeTransport {
        HttpApiResponse post(String url, Map<String, String> headers, String body) throws IOException, InterruptedException;
    }

    @FunctionalInterface
    public interface ResendHttpTransport {
        HttpApiResponse postJson(String url, String bearerToken, String jsonBody) throws IOException, InterruptedException;
    }

    private final JavaMailSender mailSender;
    private final ObjectMapper objectMapper;
    private final HttpExchangeTransport httpTransport;
    private final boolean mailEnabled;
    private final String mailProvider;
    private final String mailHost;
    private final int mailPort;
    private final String mailUsername;
    private final String mailPassword;
    private final String fromAddress;
    private final String fromName;
    private final String portalBaseUrl;
    private final String gmailClientId;
    private final String gmailClientSecret;
    private final String gmailRefreshToken;
    private final String gmailSenderEmail;
    private final String gmailFromName;
    private final String gmailTokenUrl;
    private final String gmailSendUrl;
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
            @Value("${app.mail.gmail.client-id:}") String gmailClientId,
            @Value("${app.mail.gmail.client-secret:}") String gmailClientSecret,
            @Value("${app.mail.gmail.refresh-token:}") String gmailRefreshToken,
            @Value("${app.mail.gmail.sender-email:dvnsabhiram071@gmail.com}") String gmailSenderEmail,
            @Value("${app.mail.gmail.from-name:SMART-ATTEND}") String gmailFromName,
            @Value("${app.mail.gmail.token-url:https://oauth2.googleapis.com/token}") String gmailTokenUrl,
            @Value("${app.mail.gmail.send-url:https://gmail.googleapis.com/gmail/v1/users/me/messages/send}") String gmailSendUrl,
            @Value("${app.mail.resend.api-key:}") String resendApiKey,
            @Value("${app.mail.resend.api-url:https://api.resend.com/emails}") String resendApiUrl,
            @Value("${app.mail.resend.from:onboarding@resend.dev}") String resendFromAddress,
            @Value("${app.mail.resend.from-name:SMART-ATTEND}") String resendFromName) {
        this(
                mailSender,
                objectMapper,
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
                gmailClientId,
                gmailClientSecret,
                gmailRefreshToken,
                gmailSenderEmail,
                gmailFromName,
                gmailTokenUrl,
                gmailSendUrl,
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
                "",
                "",
                "dvnsabhiram071@gmail.com",
                "SMART-ATTEND",
                DEFAULT_GMAIL_TOKEN_URL,
                DEFAULT_GMAIL_SEND_URL,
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
            String resendFromAddress,
            String resendFromName) {
        this(
                mailSender,
                objectMapper,
                wrapResendTransport(resendTransport),
                mailEnabled,
                mailProvider,
                mailHost,
                mailPort,
                mailUsername,
                mailPassword,
                fromAddress,
                fromName,
                portalBaseUrl,
                "",
                "",
                "",
                "dvnsabhiram071@gmail.com",
                "SMART-ATTEND",
                DEFAULT_GMAIL_TOKEN_URL,
                DEFAULT_GMAIL_SEND_URL,
                resendApiKey,
                resendApiUrl,
                resendFromAddress,
                resendFromName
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
            HttpExchangeTransport httpTransport,
            boolean mailEnabled,
            String mailProvider,
            String mailHost,
            int mailPort,
            String mailUsername,
            String mailPassword,
            String fromAddress,
            String fromName,
            String portalBaseUrl,
            String gmailClientId,
            String gmailClientSecret,
            String gmailRefreshToken,
            String gmailSenderEmail,
            String gmailFromName,
            String gmailTokenUrl,
            String gmailSendUrl,
            String resendApiKey,
            String resendApiUrl,
            String resendFromAddress,
            String resendFromName) {
        this.mailSender = mailSender;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.httpTransport = httpTransport != null ? httpTransport : defaultHttpTransport();
        this.mailEnabled = mailEnabled;
        this.mailProvider = StringUtils.hasText(mailProvider) ? mailProvider.trim().toLowerCase(Locale.ROOT) : "auto";
        this.mailHost = mailHost != null ? mailHost.trim() : "";
        this.mailPort = mailPort;
        this.mailUsername = mailUsername != null ? mailUsername.trim() : "";
        this.mailPassword = mailPassword != null ? mailPassword.trim() : "";
        this.fromAddress = StringUtils.hasText(fromAddress) ? fromAddress.trim() : this.mailUsername;
        this.fromName = StringUtils.hasText(fromName) ? fromName.trim() : "SMART-ATTEND";
        this.portalBaseUrl = portalBaseUrl != null ? portalBaseUrl.replaceAll("/+$", "") : "http://localhost:5173";
        this.gmailClientId = gmailClientId != null ? gmailClientId.trim() : "";
        this.gmailClientSecret = gmailClientSecret != null ? gmailClientSecret.trim() : "";
        this.gmailRefreshToken = gmailRefreshToken != null ? gmailRefreshToken.trim() : "";
        this.gmailSenderEmail = StringUtils.hasText(gmailSenderEmail) ? gmailSenderEmail.trim() : "dvnsabhiram071@gmail.com";
        this.gmailFromName = StringUtils.hasText(gmailFromName) ? gmailFromName.trim() : "SMART-ATTEND";
        this.gmailTokenUrl = StringUtils.hasText(gmailTokenUrl) ? gmailTokenUrl.trim() : DEFAULT_GMAIL_TOKEN_URL;
        this.gmailSendUrl = StringUtils.hasText(gmailSendUrl) ? gmailSendUrl.trim() : DEFAULT_GMAIL_SEND_URL;
        this.resendApiKey = resendApiKey != null ? resendApiKey.trim() : "";
        this.resendApiUrl = StringUtils.hasText(resendApiUrl) ? resendApiUrl.trim() : DEFAULT_RESEND_URL;
        this.resendFromAddress = StringUtils.hasText(resendFromAddress) ? resendFromAddress.trim() : "onboarding@resend.dev";
        this.resendFromName = StringUtils.hasText(resendFromName) ? resendFromName.trim() : "SMART-ATTEND";
    }

    private static HttpExchangeTransport wrapResendTransport(ResendHttpTransport legacyTransport) {
        if (legacyTransport == null) {
            return defaultHttpTransport();
        }
        return (url, headers, body) -> {
            String auth = headers != null ? headers.getOrDefault("Authorization", "") : "";
            String token = auth.startsWith("Bearer ") ? auth.substring("Bearer ".length()) : auth;
            return legacyTransport.postJson(url, token, body);
        };
    }

    private static HttpExchangeTransport defaultHttpTransport() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        return (url, headers, body) -> {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(HTTP_REQUEST_TIMEOUT)
                    .header("Accept", "application/json")
                    .header("User-Agent", "smart-attend-backend/1.0")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            if (headers != null) {
                headers.forEach(builder::header);
            }
            HttpResponse<String> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            return new HttpApiResponse(response.statusCode(), response.body());
        };
    }

    public boolean hasAnyGmailOAuthSetting() {
        return StringUtils.hasText(gmailClientId)
                || StringUtils.hasText(gmailClientSecret)
                || StringUtils.hasText(gmailRefreshToken);
    }

    public boolean isUsingGmailApi() {
        if ("gmail".equals(mailProvider)) {
            return true;
        }
        if ("resend".equals(mailProvider) || "smtp".equals(mailProvider)) {
            return false;
        }
        return hasAnyGmailOAuthSetting();
    }

    public boolean isGmailApiConfigured() {
        return mailEnabled
                && StringUtils.hasText(gmailClientId)
                && StringUtils.hasText(gmailClientSecret)
                && StringUtils.hasText(gmailRefreshToken)
                && StringUtils.hasText(gmailSenderEmail)
                && gmailTokenUrl.startsWith("https://")
                && gmailSendUrl.startsWith("https://");
    }

    public boolean isUsingResend() {
        if (isUsingGmailApi()) {
            return false;
        }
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
        if (isUsingGmailApi()) {
            return isGmailApiConfigured();
        }
        if (isUsingResend()) {
            return isResendConfigured();
        }
        return isSmtpConfigured();
    }

    public EmailDeliveryResult testSmtpConnection() {
        if (!mailEnabled) {
            return new EmailDeliveryResult(false, "Email delivery is disabled on the server (MAIL_ENABLED=false).");
        }
        if (isUsingGmailApi()) {
            if (!StringUtils.hasText(gmailClientId) || !StringUtils.hasText(gmailClientSecret) || !StringUtils.hasText(gmailRefreshToken)) {
                return new EmailDeliveryResult(false, "Gmail API OAuth credentials are incomplete (check GMAIL_CLIENT_ID, GMAIL_CLIENT_SECRET, and GMAIL_REFRESH_TOKEN).");
            }
            if (!StringUtils.hasText(gmailSenderEmail)) {
                return new EmailDeliveryResult(false, "Gmail sender email is missing (set GMAIL_SENDER_EMAIL).");
            }
            if (!gmailTokenUrl.startsWith("https://") || !gmailSendUrl.startsWith("https://")) {
                return new EmailDeliveryResult(false, "Gmail API URLs must use HTTPS.");
            }
            return new EmailDeliveryResult(true, null);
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
            return new EmailDeliveryResult(false, "Email delivery is not configured on the server.");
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
        String transportSummary;
        if (isUsingGmailApi()) {
            transportSummary = "- Transport: Gmail API (OAuth 2.0 HTTPS, Port 443 TLS)\n- Sender: " + gmailSenderEmail;
        } else if (isUsingResend()) {
            transportSummary = "- Transport: Resend HTTPS API (Port 443 TLS)\n- Sender: " + resendFromAddress;
        } else {
            transportSummary = "- SMTP Host: " + mailHost + "\n- SMTP Port: " + mailPort + "\n- Transport: STARTTLS + Authenticated SMTP";
        }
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
            String reason = "Email delivery is disabled on the server (MAIL_ENABLED=false).";
            log.warn("Email not delivered to {}: {}", to, reason);
            return new EmailDeliveryResult(false, reason);
        }

        // Single-provider dispatch per invocation avoids duplicate emails on transient errors.
        if (isUsingGmailApi()) {
            return sendViaGmailApi(to, subject, body);
        }
        if (isUsingResend()) {
            return sendViaResendApi(to, subject, body);
        }
        return sendViaSmtp(to, subject, body);
    }

    private EmailDeliveryResult sendViaGmailApi(String to, String subject, String body) {
        if (!StringUtils.hasText(gmailClientId) || !StringUtils.hasText(gmailClientSecret) || !StringUtils.hasText(gmailRefreshToken)) {
            String reason = "Gmail API OAuth credentials are incomplete. Set GMAIL_CLIENT_ID, GMAIL_CLIENT_SECRET, and GMAIL_REFRESH_TOKEN.";
            log.warn("Email not delivered via Gmail API to {}: {}", to, reason);
            return new EmailDeliveryResult(false, reason);
        }
        if (!StringUtils.hasText(gmailSenderEmail)) {
            String reason = "Gmail sender email is missing. Set GMAIL_SENDER_EMAIL.";
            log.warn("Email not delivered via Gmail API to {}: {}", to, reason);
            return new EmailDeliveryResult(false, reason);
        }
        if (!gmailTokenUrl.startsWith("https://") || !gmailSendUrl.startsWith("https://")) {
            return new EmailDeliveryResult(false, "Gmail API endpoints must use HTTPS.");
        }

        String freshAccessToken = "";
        try {
            freshAccessToken = fetchFreshGmailAccessToken();
            String encodedRawMessage = encodeRawMimeMessage(gmailSenderEmail, gmailFromName, to.trim(), subject, body);
            String jsonBody = objectMapper.writeValueAsString(Map.of("raw", encodedRawMessage));

            HttpApiResponse sendResponse = httpTransport.post(
                    gmailSendUrl,
                    Map.of(
                            "Authorization", "Bearer " + freshAccessToken,
                            "Content-Type", "application/json"
                    ),
                    jsonBody
            );

            if (sendResponse.statusCode() >= 200 && sendResponse.statusCode() < 300) {
                String messageId = extractJsonText(sendResponse.body(), "id");
                if (!StringUtils.hasText(messageId)) {
                    log.error("Gmail API returned HTTP {} for {} without a message id", sendResponse.statusCode(), to);
                    return new EmailDeliveryResult(false, "Gmail API did not return a message delivery ID.");
                }
                log.info("Email delivered via Gmail API to {} (messageId={}, subject='{}')", to, messageId, subject);
                return new EmailDeliveryResult(true, null);
            }

            String apiError = extractGmailApiError(sendResponse.statusCode(), sendResponse.body(), freshAccessToken);
            log.error("Gmail API send failed for {} (HTTP {}): {}", to, sendResponse.statusCode(), apiError);
            return new EmailDeliveryResult(false, apiError);
        } catch (GmailOAuthException ex) {
            log.error("Gmail OAuth token refresh failed for {}: {}", to, ex.getMessage());
            return new EmailDeliveryResult(false, ex.getMessage());
        } catch (HttpTimeoutException ex) {
            log.error("Gmail API request timed out for {}: {}", to, sanitizeSecretErrors(ex.getMessage(), freshAccessToken));
            return new EmailDeliveryResult(false, "Gmail API request timed out over HTTPS. Please retry.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new EmailDeliveryResult(false, "Gmail API request was interrupted.");
        } catch (Exception ex) {
            String safeError = sanitizeSecretErrors(ex.getMessage(), freshAccessToken);
            log.error("Gmail API delivery failed for {}: {}", to, safeError);
            return new EmailDeliveryResult(false, "Unable to deliver email via Gmail API: " + safeError);
        }
    }

    private String fetchFreshGmailAccessToken() throws IOException, InterruptedException {
        String formBody = "client_id=" + URLEncoder.encode(gmailClientId, StandardCharsets.UTF_8)
                + "&client_secret=" + URLEncoder.encode(gmailClientSecret, StandardCharsets.UTF_8)
                + "&refresh_token=" + URLEncoder.encode(gmailRefreshToken, StandardCharsets.UTF_8)
                + "&grant_type=refresh_token";

        HttpApiResponse tokenResponse = httpTransport.post(
                gmailTokenUrl,
                Map.of("Content-Type", "application/x-www-form-urlencoded"),
                formBody
        );

        if (tokenResponse.statusCode() < 200 || tokenResponse.statusCode() >= 300) {
            String oauthErr = extractOAuthError(tokenResponse.statusCode(), tokenResponse.body());
            throw new GmailOAuthException(oauthErr);
        }

        String accessToken = extractJsonText(tokenResponse.body(), "access_token");
        if (!StringUtils.hasText(accessToken)) {
            throw new GmailOAuthException("Google OAuth did not return an access_token.");
        }
        return accessToken;
    }

    private String encodeRawMimeMessage(String senderEmail, String senderName, String to, String subject, String body)
            throws MessagingException, IOException {
        Session session = Session.getInstance(new Properties());
        MimeMessage message = new MimeMessage(session);
        String cleanEmail = senderEmail.replaceAll("[<>\\r\\n]", "").trim();
        String cleanName = StringUtils.hasText(senderName)
                ? senderName.replaceAll("[\"<>\\r\\n]", "").trim()
                : "";
        message.setFrom(cleanName.isEmpty()
                ? new InternetAddress(cleanEmail)
                : new InternetAddress(cleanEmail, cleanName, "UTF-8"));
        message.setRecipient(jakarta.mail.Message.RecipientType.TO, new InternetAddress(to));
        message.setSubject(subject, "UTF-8");
        message.setText(body, "UTF-8");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        message.writeTo(out);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    private String extractOAuthError(int statusCode, String responseBody) {
        String errorCode = "";
        String errorDesc = "";
        if (StringUtils.hasText(responseBody)) {
            try {
                JsonNode root = objectMapper.readTree(responseBody);
                errorCode = root.path("error").asText("").trim();
                errorDesc = root.path("error_description").asText("").trim();
            } catch (Exception ignored) {
                // Fall through to safe status error
            }
        }
        String safeDesc = sanitizeSecretErrors(errorDesc, "");
        if ("invalid_grant".equalsIgnoreCase(errorCode)) {
            return "Gmail OAuth refresh token is invalid, expired, or revoked (invalid_grant). Re-authorize Gmail OAuth and update GMAIL_REFRESH_TOKEN.";
        }
        if ("invalid_client".equalsIgnoreCase(errorCode) || statusCode == 401) {
            return "Gmail OAuth client authentication failed (HTTP " + statusCode + "). Check GMAIL_CLIENT_ID and GMAIL_CLIENT_SECRET.";
        }
        if (StringUtils.hasText(errorCode) || StringUtils.hasText(safeDesc)) {
            return "Gmail OAuth token error (HTTP " + statusCode + "): "
                    + (StringUtils.hasText(errorCode) ? errorCode + (StringUtils.hasText(safeDesc) ? " - " + safeDesc : "") : safeDesc);
        }
        return "Gmail OAuth token endpoint returned HTTP " + statusCode + ".";
    }

    private String extractGmailApiError(int statusCode, String responseBody, String accessToken) {
        String apiMessage = "";
        if (StringUtils.hasText(responseBody)) {
            try {
                JsonNode root = objectMapper.readTree(responseBody);
                apiMessage = root.path("error").path("message").asText("").trim();
                if (!StringUtils.hasText(apiMessage)) {
                    apiMessage = root.path("message").asText("").trim();
                }
            } catch (Exception ignored) {
                // Fall through to status message
            }
        }
        String safeDetail = sanitizeSecretErrors(apiMessage, accessToken);
        if (statusCode == 401) {
            return "Gmail API authorization failed (HTTP 401). Check OAuth token and gmail.send scope.";
        }
        if (statusCode == 403) {
            return StringUtils.hasText(safeDetail)
                    ? "Gmail API denied permission (HTTP 403): " + safeDetail
                    : "Gmail API permission denied (HTTP 403). Verify Gmail API is enabled and gmail.send scope is granted.";
        }
        if (statusCode == 429) {
            return "Gmail API sending quota exceeded (HTTP 429). Please wait and retry.";
        }
        return StringUtils.hasText(safeDetail)
                ? "Gmail API returned HTTP " + statusCode + ": " + safeDetail
                : "Gmail API returned HTTP " + statusCode + ".";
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
            HttpApiResponse response = httpTransport.post(
                    resendApiUrl,
                    Map.of(
                            "Authorization", "Bearer " + resendApiKey,
                            "Content-Type", "application/json"
                    ),
                    jsonBody
            );

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                String messageId = extractJsonText(response.body(), "id");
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

    private String extractJsonText(String responseBody, String fieldName) {
        if (!StringUtils.hasText(responseBody)) {
            return "";
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            return root.path(fieldName).asText("").trim();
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
        return sanitizeSecretErrors(raw, "");
    }

    private String sanitizeSecretErrors(String raw, String accessToken) {
        if (!StringUtils.hasText(raw)) {
            return "Email service error.";
        }
        String msg = raw;
        for (String secret : List.of(mailPassword, mailUsername, resendApiKey, gmailClientId, gmailClientSecret, gmailRefreshToken, accessToken != null ? accessToken : "")) {
            if (StringUtils.hasText(secret)) {
                msg = msg.replace(secret, "[REDACTED]");
            }
        }
        msg = msg.replaceAll("re_[A-Za-z0-9_]{8,}", "[REDACTED]");
        msg = msg.replaceAll("ya29\\.[A-Za-z0-9._-]+", "[REDACTED]");
        msg = msg.replaceAll("1//[A-Za-z0-9_-]{12,}", "[REDACTED]");
        return msg.length() > 300 ? msg.substring(0, 300) : msg;
    }

    private static final class GmailOAuthException extends RuntimeException {
        GmailOAuthException(String message) {
            super(message);
        }
    }
}
