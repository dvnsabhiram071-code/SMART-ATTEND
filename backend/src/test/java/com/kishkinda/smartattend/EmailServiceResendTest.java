
package com.kishkinda.smartattend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kishkinda.smartattend.service.EmailService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

import java.net.http.HttpTimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EmailServiceResendTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void resendHttpsApiDeliversStudentCredentialsWithoutDuplicateCalls() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        AtomicInteger callCount = new AtomicInteger(0);
        AtomicReference<String> capturedUrl = new AtomicReference<>();
        AtomicReference<String> capturedToken = new AtomicReference<>();
        AtomicReference<String> capturedBody = new AtomicReference<>();

        EmailService service = new EmailService(
                mailSender,
                objectMapper,
                (url, token, body) -> {
                    callCount.incrementAndGet();
                    capturedUrl.set(url);
                    capturedToken.set(token);
                    capturedBody.set(body);
                    return new EmailService.HttpApiResponse(200, "{\"id\":\"email_resend_abc123\"}");
                },
                true,
                "auto",
                "smtp.gmail.com",
                587,
                "unused@gmail.com",
                "unused-smtp-pw",
                "noreply@kishkindauniversity.example",
                "SMART ATTEND - Kishkinda University",
                "https://smart-attend-azure.vercel.app",
                "re_test_mock_secret_key_9999",
                "https://api.resend.com/emails",
                "onboarding@resend.dev",
                "SMART-ATTEND"
        );

        assertThat(service.isUsingResend()).isTrue();
        assertThat(service.isEmailConfigured()).isTrue();
        assertThat(service.testSmtpConnection().delivered()).isTrue();

        EmailService.EmailDeliveryResult result = service.sendStudentCredentialsEmail(
                "student@kishkinda.edu.in",
                "Manikanta",
                "KUB26CSE002",
                "Computer Science and Engineering",
                1,
                "A",
                "TempPass!98765",
                "https://smart-attend-azure.vercel.app/login"
        );

        assertThat(result.delivered()).isTrue();
        assertThat(result.errorMessage()).isNull();
        assertThat(callCount.get()).isEqualTo(1);
        assertThat(capturedUrl.get()).isEqualTo("https://api.resend.com/emails");
        assertThat(capturedToken.get()).isEqualTo("re_test_mock_secret_key_9999");

        JsonNode json = objectMapper.readTree(capturedBody.get());
        assertThat(json.get("from").asText()).isEqualTo("SMART-ATTEND <onboarding@resend.dev>");
        assertThat(json.get("to").get(0).asText()).isEqualTo("student@kishkinda.edu.in");
        assertThat(json.get("subject").asText()).isEqualTo("Welcome to SMART ATTEND – Your Student Account Details.");
        assertThat(json.get("text").asText()).contains("KUB26CSE002", "TempPass!98765", "24 hours");

        // Must never fall back to blocked SMTP when Resend is active
        verifyNoInteractions(mailSender);
    }

    @Test
    void resendErrorsRedactedAndStrictSuccessValidationEnforced() {
        JavaMailSender mailSender = mock(JavaMailSender.class);

        // 1. Invalid API key (HTTP 401)
        EmailService unauthorizedService = new EmailService(
                mailSender, objectMapper,
                (u, t, b) -> new EmailService.HttpApiResponse(401, "{\"statusCode\":401,\"message\":\"API key re_test_secret_123456 is invalid\"}"),
                true, "resend", "", 587, "", "", "", "SMART ATTEND", "https://smart-attend-azure.vercel.app",
                "re_test_secret_123456", "https://api.resend.com/emails", "noreply@kishkindauniversity.example"
        );
        EmailService.EmailDeliveryResult r401 = unauthorizedService.sendTestEmail("admin@kishkinda.edu.in", "ADMIN001");
        assertThat(r401.delivered()).isFalse();
        assertThat(r401.errorMessage()).contains("401");
        assertThat(r401.errorMessage()).doesNotContain("re_test_secret_123456");

        // 2. Domain verification rejection (HTTP 403)
        EmailService unverifiedDomainService = new EmailService(
                mailSender, objectMapper,
                (u, t, b) -> new EmailService.HttpApiResponse(403, "{\"statusCode\":403,\"message\":\"The domain is not verified.\"}"),
                true, "resend", "", 587, "", "", "", "SMART ATTEND", "https://smart-attend-azure.vercel.app",
                "re_test_secret_123456", "https://api.resend.com/emails", "noreply@unverified.example"
        );
        EmailService.EmailDeliveryResult r403 = unverifiedDomainService.sendTestEmail("admin@kishkinda.edu.in", "ADMIN001");
        assertThat(r403.delivered()).isFalse();
        assertThat(r403.errorMessage()).contains("403").contains("not verified");

        // 3. 200 OK missing confirmation id must NOT report success
        EmailService noIdService = new EmailService(
                mailSender, objectMapper,
                (u, t, b) -> new EmailService.HttpApiResponse(200, "{}"),
                true, "resend", "", 587, "", "", "", "SMART ATTEND", "https://smart-attend-azure.vercel.app",
                "re_test_secret_123456", "https://api.resend.com/emails", "noreply@kishkindauniversity.example"
        );
        EmailService.EmailDeliveryResult rNoId = noIdService.sendTestEmail("admin@kishkinda.edu.in", "ADMIN001");
        assertThat(rNoId.delivered()).isFalse();
        assertThat(rNoId.errorMessage()).contains("confirmation ID");

        // 4. Timeout occurs cleanly with single attempt (no duplicates)
        AtomicInteger timeoutCalls = new AtomicInteger(0);
        EmailService timeoutService = new EmailService(
                mailSender, objectMapper,
                (u, t, b) -> {
                    timeoutCalls.incrementAndGet();
                    throw new HttpTimeoutException("request timed out");
                },
                true, "resend", "", 587, "", "", "", "SMART ATTEND", "https://smart-attend-azure.vercel.app",
                "re_test_secret_123456", "https://api.resend.com/emails", "noreply@kishkindauniversity.example"
        );
        EmailService.EmailDeliveryResult rTimeout = timeoutService.sendTestEmail("admin@kishkinda.edu.in", "ADMIN001");
        assertThat(rTimeout.delivered()).isFalse();
        assertThat(rTimeout.errorMessage()).contains("timed out");
        assertThat(timeoutCalls.get()).isEqualTo(1);

        verifyNoInteractions(mailSender);
    }

    @Test
    void localAutoModeFallsBackToSmtpWhenResendApiKeyIsBlank() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));

        EmailService localSmtpService = new EmailService(
                mailSender,
                objectMapper,
                (u, t, b) -> {
                    throw new AssertionError("Resend transport should not be called when RESEND_API_KEY is empty");
                },
                true,
                "auto",
                "smtp.gmail.com",
                587,
                "local@kishkinda.edu.in",
                "local-app-pw",
                "local@kishkinda.edu.in",
                "SMART ATTEND",
                "http://localhost:5173",
                "",
                "https://api.resend.com/emails",
                ""
        );

        assertThat(localSmtpService.isUsingResend()).isFalse();
        EmailService.EmailDeliveryResult result = localSmtpService.sendTestEmail("local@kishkinda.edu.in", "ADMIN001");
        assertThat(result.delivered()).isTrue();
        verify(mailSender, times(1)).send(any(MimeMessage.class));
    }
}
