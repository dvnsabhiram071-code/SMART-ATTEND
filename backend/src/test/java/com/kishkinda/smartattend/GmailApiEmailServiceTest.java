package com.kishkinda.smartattend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kishkinda.smartattend.service.EmailService;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

class GmailApiEmailServiceTest {

    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String SEND_URL = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";

    private record RecordedCall(String url, Map<String, String> headers, String body) {}

    private EmailService createService(
            JavaMailSender mailSender,
            EmailService.HttpExchangeTransport transport,
            boolean mailEnabled,
            String mailProvider,
            String clientId,
            String clientSecret,
            String refreshToken,
            String senderEmail) {
        return new EmailService(
                mailSender,
                new ObjectMapper(),
                transport,
                mailEnabled,
                mailProvider,
                "",
                587,
                "",
                "",
                senderEmail,
                "SMART-ATTEND",
                "https://smart-attend-azure.vercel.app",
                clientId,
                clientSecret,
                refreshToken,
                senderEmail,
                "SMART-ATTEND",
                TOKEN_URL,
                SEND_URL,
                "",
                "https://api.resend.com/emails",
                "onboarding@resend.dev",
                "SMART-ATTEND");
    }

    @Test
    void studentCredentialsEmailUsesGmailOAuthAndNeverTouchesSmtp() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        List<RecordedCall> calls = new ArrayList<>();

        EmailService.HttpExchangeTransport transport = (url, headers, body) -> {
            calls.add(new RecordedCall(url, headers, body));
            if (TOKEN_URL.equals(url)) {
                return new EmailService.HttpApiResponse(
                        200, "{\"access_token\":\"ya29.mock-fresh-access-token\",\"expires_in\":3599}");
            }
            if (SEND_URL.equals(url)) {
                return new EmailService.HttpApiResponse(200, "{\"id\":\"gmail-msg-101\"}");
            }
            throw new AssertionError("Unexpected URL: " + url);
        };

        EmailService service = createService(
                mailSender,
                transport,
                true,
                "gmail",
                "test-client-id.apps.googleusercontent.com",
                "test-client-secret-value",
                "1//test-refresh-token-value",
                "dvnsabhiram071@gmail.com");

        assertTrue(service.isUsingGmailApi());
        assertTrue(service.isGmailApiConfigured());
        assertTrue(service.isEmailConfigured());

        EmailService.EmailDeliveryResult result = service.sendStudentCredentialsEmail(
                "student@kishkinda.edu",
                "Manikanta",
                "KUB26CSE002",
                "Computer Science",
                4,
                "A",
                "Temp#Pass9876",
                "https://smart-attend-azure.vercel.app/login");

        assertTrue(result.delivered(), result.errorMessage());
        assertEquals(2, calls.size());

        RecordedCall oauthCall = calls.get(0);
        assertEquals(TOKEN_URL, oauthCall.url());
        assertEquals("application/x-www-form-urlencoded", oauthCall.headers().get("Content-Type"));
        assertTrue(oauthCall.body().contains("grant_type=refresh_token"));
        assertTrue(oauthCall.body().contains("client_id=test-client-id.apps.googleusercontent.com"));
        assertTrue(oauthCall.body().contains("client_secret=test-client-secret-value"));
        assertTrue(oauthCall.body().contains("refresh_token=1%2F%2Ftest-refresh-token-value"));

        RecordedCall sendCall = calls.get(1);
        assertEquals(SEND_URL, sendCall.url());
        assertEquals("Bearer ya29.mock-fresh-access-token", sendCall.headers().get("Authorization"));
        assertEquals("application/json", sendCall.headers().get("Content-Type"));

        JsonNode payload = new ObjectMapper().readTree(sendCall.body());
        String raw = payload.path("raw").asText();
        String decodedMime = new String(Base64.getUrlDecoder().decode(raw), StandardCharsets.UTF_8);

        assertTrue(decodedMime.contains("From: SMART-ATTEND <dvnsabhiram071@gmail.com>"));
        assertTrue(decodedMime.contains("To: student@kishkinda.edu"));
        assertTrue(decodedMime.contains("Subject: "));
        assertTrue(decodedMime.contains("KUB26CSE002"));
        assertTrue(decodedMime.contains("Temp#Pass9876"));
        verifyNoInteractions(mailSender);
    }

    @Test
    void facultyOtpLowAttendanceAndAdminTestWorkflowsUseGmailApi() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        List<String> calledUrls = new ArrayList<>();

        EmailService.HttpExchangeTransport transport = (url, headers, body) -> {
            calledUrls.add(url);
            if (TOKEN_URL.equals(url)) {
                return new EmailService.HttpApiResponse(200, "{\"access_token\":\"ya29.mock-token\"}");
            }
            return new EmailService.HttpApiResponse(200, "{\"id\":\"gmail-msg-200\"}");
        };

        EmailService service = createService(
                mailSender,
                transport,
                true,
                "auto",
                "client-id",
                "client-secret",
                "1//refresh-token",
                "dvnsabhiram071@gmail.com");

        assertTrue(service.isUsingGmailApi());
        assertTrue(service.sendFacultyCredentialsEmail(
                "faculty@kishkinda.edu",
                "Dr. Rao",
                "KUB001",
                "CSE",
                "Professor",
                "Fac#Temp1234",
                "https://smart-attend-azure.vercel.app/login").delivered());
        assertTrue(service.sendPasswordResetOtp("user@kishkinda.edu", "Asha", "654321").delivered());
        assertTrue(service.sendLowAttendanceAlert("student@kishkinda.edu", "Ravi", "KUB26CSE005", 64.5, 75.0).delivered());
        assertTrue(service.sendTestEmail("admin@kishkinda.edu", "dvnsabhiram071@gmail.com").delivered());
        assertTrue(service.testSmtpConnection().delivered());

        assertEquals(8, calledUrls.size());
        verifyNoInteractions(mailSender);
    }

    @Test
    void oauthRefreshFailureRedactsSecretsAndSkipsGmailSend() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        List<String> calledUrls = new ArrayList<>();

        EmailService.HttpExchangeTransport unauthorizedTransport = (url, headers, body) -> {
            calledUrls.add(url);
            return new EmailService.HttpApiResponse(
                    401,
                    "{\"error\":\"invalid_client\",\"error_description\":\"Bad secret very-secret-client-secret and 1//very-secret-refresh\"}");
        };

        EmailService unauthorizedService = createService(
                mailSender,
                unauthorizedTransport,
                true,
                "gmail",
                "my-client-id",
                "very-secret-client-secret",
                "1//very-secret-refresh",
                "dvnsabhiram071@gmail.com");

        EmailService.EmailDeliveryResult r401 = unauthorizedService.sendTestEmail("admin@kishkinda.edu", "Admin");

        assertFalse(r401.delivered());
        assertEquals(1, calledUrls.size());
        assertEquals(TOKEN_URL, calledUrls.get(0));
        assertTrue(r401.errorMessage().contains("HTTP 401"));
        assertFalse(r401.errorMessage().contains("very-secret-client-secret"));
        assertFalse(r401.errorMessage().contains("1//very-secret-refresh"));

        EmailService.HttpExchangeTransport redactedDescTransport = (url, headers, body) -> new EmailService.HttpApiResponse(
                400,
                "{\"error\":\"unauthorized_client\",\"error_description\":\"Rejected very-secret-client-secret and 1//very-secret-refresh\"}");

        EmailService redactedDescService = createService(
                mailSender,
                redactedDescTransport,
                true,
                "gmail",
                "my-client-id",
                "very-secret-client-secret",
                "1//very-secret-refresh",
                "dvnsabhiram071@gmail.com");

        EmailService.EmailDeliveryResult r400 = redactedDescService.sendTestEmail("admin@kishkinda.edu", "Admin");

        assertFalse(r400.delivered());
        assertFalse(r400.errorMessage().contains("very-secret-client-secret"));
        assertFalse(r400.errorMessage().contains("1//very-secret-refresh"));
        assertTrue(r400.errorMessage().contains("[REDACTED]"));
        verifyNoInteractions(mailSender);
    }

    @Test
    void gmailSendScopeErrorRedactsBearerToken() {
        JavaMailSender mailSender = mock(JavaMailSender.class);

        EmailService.HttpExchangeTransport transport = (url, headers, body) -> {
            if (TOKEN_URL.equals(url)) {
                return new EmailService.HttpApiResponse(200, "{\"access_token\":\"ya29.super-secret-token-value\"}");
            }
            return new EmailService.HttpApiResponse(
                    403,
                    "{\"error\":{\"code\":403,\"message\":\"Insufficient Permission for ya29.super-secret-token-value\"}}");
        };

        EmailService service = createService(
                mailSender,
                transport,
                true,
                "gmail",
                "client-id",
                "client-secret",
                "1//refresh-token",
                "dvnsabhiram071@gmail.com");

        EmailService.EmailDeliveryResult result = service.sendPasswordResetOtp("user@kishkinda.edu", "Asha", "123456");

        assertFalse(result.delivered());
        assertFalse(result.errorMessage().contains("ya29.super-secret-token-value"));
        assertTrue(result.errorMessage().contains("Insufficient Permission"));
        assertTrue(result.errorMessage().contains("[REDACTED]"));
        verifyNoInteractions(mailSender);
    }

    @Test
    void gmailMissingMessageIdOrTimeoutReturnsClearError() {
        JavaMailSender mailSender = mock(JavaMailSender.class);

        EmailService.HttpExchangeTransport missingIdTransport = (url, headers, body) -> {
            if (TOKEN_URL.equals(url)) {
                return new EmailService.HttpApiResponse(200, "{\"access_token\":\"ya29.token\"}");
            }
            return new EmailService.HttpApiResponse(200, "{}");
        };

        EmailService missingIdService = createService(
                mailSender,
                missingIdTransport,
                true,
                "gmail",
                "client-id",
                "client-secret",
                "1//refresh-token",
                "dvnsabhiram071@gmail.com");

        EmailService.EmailDeliveryResult missingIdResult =
                missingIdService.sendTestEmail("admin@kishkinda.edu", "Admin");
        assertFalse(missingIdResult.delivered());
        assertTrue(missingIdResult.errorMessage().contains("message delivery ID"));

        EmailService.HttpExchangeTransport timeoutTransport = (url, headers, body) -> {
            throw new HttpTimeoutException("connect timed out");
        };

        EmailService timeoutService = createService(
                mailSender,
                timeoutTransport,
                true,
                "gmail",
                "client-id",
                "client-secret",
                "1//refresh-token",
                "dvnsabhiram071@gmail.com");

        EmailService.EmailDeliveryResult timeoutResult =
                timeoutService.sendTestEmail("admin@kishkinda.edu", "Admin");
        assertFalse(timeoutResult.delivered());
        assertTrue(timeoutResult.errorMessage().contains("timed out"));
        verifyNoInteractions(mailSender);
    }

    @Test
    void disabledOrIncompleteGmailConfigurationMakesZeroHttpCalls() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        List<String> calls = new ArrayList<>();
        EmailService.HttpExchangeTransport transport = (url, headers, body) -> {
            calls.add(url);
            return new EmailService.HttpApiResponse(200, "{}");
        };

        EmailService disabledService = createService(
                mailSender,
                transport,
                false,
                "gmail",
                "client-id",
                "client-secret",
                "1//refresh-token",
                "dvnsabhiram071@gmail.com");

        EmailService.EmailDeliveryResult disabledResult =
                disabledService.sendTestEmail("admin@kishkinda.edu", "Admin");
        assertFalse(disabledResult.delivered());
        assertTrue(disabledResult.errorMessage().contains("MAIL_ENABLED=false"));

        EmailService incompleteService = createService(
                mailSender,
                transport,
                true,
                "gmail",
                "client-id",
                "",
                "",
                "dvnsabhiram071@gmail.com");

        EmailService.EmailDeliveryResult incompleteResult =
                incompleteService.sendTestEmail("admin@kishkinda.edu", "Admin");
        assertFalse(incompleteResult.delivered());
        assertTrue(incompleteResult.errorMessage().contains("GMAIL_CLIENT_ID"));
        assertTrue(calls.isEmpty());
        verifyNoInteractions(mailSender);
    }
}
