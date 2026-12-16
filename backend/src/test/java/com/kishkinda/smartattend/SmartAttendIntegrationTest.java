package com.kishkinda.smartattend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kishkinda.smartattend.entity.Enums.EmailDeliveryStatus;
import com.kishkinda.smartattend.entity.User;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.UserRepository;
import com.kishkinda.smartattend.security.CaptchaVerifier;
import com.kishkinda.smartattend.service.EmailService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SmartAttendIntegrationTest {

    private static final String TEST_BOOTSTRAP_ADMIN_PW = "BootAdmin!" + UUID.randomUUID().toString().substring(0, 8);
    private static final String ADMIN_NEW_PW = "KishkindaAdm#2026!";

    @DynamicPropertySource
    static void configureTestEnv(DynamicPropertyRegistry registry) {
        registry.add("app.admin.initial-email", () -> "dvnsabhiram071@gmail.com");
        registry.add("app.admin.initial-password", () -> TEST_BOOTSTRAP_ADMIN_PW);
        registry.add("spring.mail.host", () -> "smtp.test.local");
        registry.add("spring.mail.username", () -> "noreply@test.local");
        registry.add("spring.mail.password", () -> "test-smtp-secret");
        registry.add("app.mail.from", () -> "noreply@test.local");
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private JavaMailSender mailSender;
    @MockitoBean private CaptchaVerifier captchaVerificationService;

    private static String adminToken;
    private static long cseId;
    private static long sem4Id;
    private static long secAId;
    private static long subId;

    @BeforeEach
    void setupMocks() {
        reset(mailSender, captchaVerificationService);
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
        when(captchaVerificationService.isConfigured()).thenReturn(true);
        when(captchaVerificationService.getSiteKey()).thenReturn("test-site-key");
        doAnswer(inv -> {
            String tok = inv.getArgument(0);
            if (!"valid-captcha-token".equals(tok)) {
                throw new AppException(HttpStatus.BAD_REQUEST, "CAPTCHA verification failed");
            }
            return null;
        }).when(captchaVerificationService).verifyToken(anyString(), any());
    }

    private String loginAdmin(String identifier, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "identifier": "%s",
                                  "password": "%s",
                                  "captchaToken": "valid-captcha-token",
                                  "institutionSubdomain": "kishkindauniversity"
                                }
                                """.formatted(identifier, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        if (json.get("requiresPasswordChange").asBoolean()) {
            String preToken = json.get("token").asText();
            // Restricted pre-auth token cannot access Admin dashboard
            mockMvc.perform(get("/api/admin/dashboard")
                            .header("Authorization", "Bearer " + preToken))
                    .andExpect(status().isForbidden());

            MvcResult chg = mockMvc.perform(post("/api/auth/first-login/change-password")
                            .header("Authorization", "Bearer " + preToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "temporaryPassword": "%s",
                                      "newPassword": "%s",
                                      "confirmPassword": "%s"
                                    }
                                    """.formatted(password, ADMIN_NEW_PW, ADMIN_NEW_PW)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.requiresPasswordChange").value(false))
                    .andReturn();
            return objectMapper.readTree(chg.getResponse().getContentAsString()).get("token").asText();
        }
        return json.get("token").asText();
    }

    private String extractTempPassword(MimeMessage msg) throws Exception {
        String text = String.valueOf(msg.getContent());
        Matcher m = Pattern.compile("Temporary Password:\\s*(\\S+)").matcher(text);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    @Order(1)
    void cleanDatabaseStartsEmptyAndAdminBootstrapsSafely() throws Exception {
        // Zero demo stats initially
        mockMvc.perform(get("/api/public/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students").value(0))
                .andExpect(jsonPath("$.faculty").value(0))
                .andExpect(jsonPath("$.departments").value(0));

        // CAPTCHA invalid token rejected on backend common login
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "identifier": "dvnsabhiram071@gmail.com",
                                  "password": "%s",
                                  "captchaToken": "bad-token"
                                }
                                """.formatted(TEST_BOOTSTRAP_ADMIN_PW)))
                .andExpect(status().isBadRequest());

        // Separate Admin login endpoint is removed
        mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "identifier": "dvnsabhiram071@gmail.com",
                                  "password": "%s",
                                  "captchaToken": "valid-captcha-token"
                                }
                                """.formatted(TEST_BOOTSTRAP_ADMIN_PW)))
                .andExpect(status().isUnauthorized());

        // Admin logs in via common /api/auth/login and completes mandatory first-login password change
        adminToken = loginAdmin("dvnsabhiram071@gmail.com", TEST_BOOTSTRAP_ADMIN_PW);
        assertThat(adminToken).isNotBlank();

        // Subsequent Admin sign-in through common /api/auth/login identifies ADMIN role directly
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "identifier": "dvnsabhiram071@gmail.com",
                                  "password": "%s",
                                  "captchaToken": "valid-captcha-token",
                                  "institutionSubdomain": "kishkindauniversity"
                                }
                                """.formatted(ADMIN_NEW_PW)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresPasswordChange").value(false))
                .andExpect(jsonPath("$.user.role").value("ADMIN"));

        // Admin dashboard reflects zero stats cleanly on empty database
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(0))
                .andExpect(jsonPath("$.totalFaculty").value(0))
                .andExpect(jsonPath("$.overallAttendancePercentage").value(0.0));

        // Setup initial academic metadata via Admin APIs
        mockMvc.perform(post("/api/academic-years")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"yearLabel": "2026-2027", "startDate": "2026-07-01", "endDate": "2027-05-31", "active": true}
                                """))
                .andExpect(status().isCreated());

        cseId = objectMapper.readTree(mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "CSE", "name": "Computer Science & Engineering", "headName": "Dr. Rao"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        sem4Id = objectMapper.readTree(mockMvc.perform(post("/api/semesters")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"semesterNumber": 4, "name": "4th Semester"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        secAId = objectMapper.readTree(mockMvc.perform(post("/api/sections")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "A", "departmentId": %d, "semesterId": %d, "capacity": 60}
                                """.formatted(cseId, sem4Id)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        subId = objectMapper.readTree(mockMvc.perform(post("/api/subjects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"subjectCode": "CS401", "name": "Enterprise Java", "credits": 4, "departmentId": %d, "semesterId": %d}
                                """.formatted(cseId, sem4Id)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    @Order(2)
    void adminCreatesStudentAndFacultyWithUniqueIdsRandomPasswordsEmailsAndMandatoryChange() throws Exception {
        // Create two students and check sequential IDs + different random temp passwords + emails sent
        ArgumentCaptor<MimeMessage> mailCaptor = ArgumentCaptor.forClass(MimeMessage.class);

        MvcResult s1Res = mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Ananya Deshmukh",
                                  "email": "ananya.d@kishkinda.edu.in",
                                  "mobileNumber": "9880112233",
                                  "gender": "FEMALE",
                                  "admissionYear": 2025,
                                  "departmentId": %d,
                                  "semesterId": %d,
                                  "sectionId": %d,
                                  "address": "Ballari"
                                }
                                """.formatted(cseId, sem4Id, secAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value("KUB25CSE001"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.emailDeliveryStatus").value("SENT"))
                .andReturn();

        MvcResult s2Res = mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Rohan Verma",
                                  "email": "rohan.v@kishkinda.edu.in",
                                  "mobileNumber": "9880112244",
                                  "gender": "MALE",
                                  "admissionYear": 2025,
                                  "departmentId": %d,
                                  "semesterId": %d,
                                  "sectionId": %d
                                }
                                """.formatted(cseId, sem4Id, secAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value("KUB25CSE002"))
                .andExpect(jsonPath("$.emailDeliveryStatus").value("SENT"))
                .andReturn();

        verify(mailSender, times(2)).send(mailCaptor.capture());
        List<MimeMessage> sentMessages = mailCaptor.getAllValues();
        assertThat(sentMessages.get(0).getSubject()).isEqualTo("Welcome to SMART ATTEND – Your Student Account Details.");
        String s1TempPw = extractTempPassword(sentMessages.get(0));
        String s2TempPw = extractTempPassword(sentMessages.get(1));
        assertThat(s1TempPw).hasSizeGreaterThanOrEqualTo(12);
        assertThat(s2TempPw).hasSizeGreaterThanOrEqualTo(12);
        assertThat(s1TempPw).isNotEqualTo(s2TempPw);

        // Duplicate email or mobile rejected
        mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Dup Student",
                                  "email": "dup@kishkinda.edu.in",
                                  "mobileNumber": "9880112233",
                                  "gender": "MALE",
                                  "admissionYear": 2025,
                                  "departmentId": %d,
                                  "semesterId": %d,
                                  "sectionId": %d
                                }
                                """.formatted(cseId, sem4Id, secAId)))
                .andExpect(status().isConflict());

        // Create Faculty with KUB001 + Faculty email subject
        MvcResult f1Res = mockMvc.perform(post("/api/admin/faculty")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Dr. Kavita Rao",
                                  "email": "kavita.rao@kishkinda.edu.in",
                                  "mobileNumber": "9845001122",
                                  "departmentId": %d,
                                  "designation": "Associate Professor"
                                }
                                """.formatted(cseId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.facultyId").value("KUB001"))
                .andExpect(jsonPath("$.emailDeliveryStatus").value("SENT"))
                .andReturn();
        long f1DbId = objectMapper.readTree(f1Res.getResponse().getContentAsString()).get("id").asLong();

        ArgumentCaptor<MimeMessage> facMailCaptor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(3)).send(facMailCaptor.capture());
        MimeMessage facMail = facMailCaptor.getAllValues().get(2);
        assertThat(facMail.getSubject()).isEqualTo("Welcome to SMART ATTEND – Your Faculty Account Details.");
        String facTempPw = extractTempPassword(facMail);

        // Faculty logs in via common /api/auth/login -> backend identifies FACULTY role + mandatory password change
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier": "KUB001", "password": "%s", "captchaToken": "valid-captcha-token"}
                                """.formatted(facTempPw)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresPasswordChange").value(true))
                .andExpect(jsonPath("$.user.role").value("FACULTY"));

        // Student logs in using MOBILE NUMBER + temp password -> mandatory password change
        MvcResult s1LoginPre = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier": "9880112233", "password": "%s", "captchaToken": "valid-captcha-token"}
                                """.formatted(s1TempPw)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresPasswordChange").value(true))
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andReturn();
        String s1PreToken = objectMapper.readTree(s1LoginPre.getResponse().getContentAsString()).get("token").asText();

        // Dashboard blocked before password change
        mockMvc.perform(get("/api/student/dashboard")
                        .header("Authorization", "Bearer " + s1PreToken))
                .andExpect(status().isForbidden());

        // Complete first-login password change -> BCrypt saved, ACTIVE, full token returned
        String s1NewPw = "AnanyaSecure#2026";
        MvcResult s1Final = mockMvc.perform(post("/api/auth/first-login/change-password")
                        .header("Authorization", "Bearer " + s1PreToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"temporaryPassword": "%s", "newPassword": "%s", "confirmPassword": "%s"}
                                """.formatted(s1TempPw, s1NewPw, s1NewPw)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresPasswordChange").value(false))
                .andReturn();
        String s1Token = objectMapper.readTree(s1Final.getResponse().getContentAsString()).get("token").asText();

        User s1User = userRepository.findByUserCodeIgnoreCase("KUB25CSE001").orElseThrow();
        assertThat(s1User.isMustChangePassword()).isFalse();
        assertThat(passwordEncoder.matches(s1NewPw, s1User.getPasswordHash())).isTrue();

        // Student cannot access Faculty or Admin APIs
        mockMvc.perform(get("/api/admin/students").header("Authorization", "Bearer " + s1Token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/faculty/dashboard").header("Authorization", "Bearer " + s1Token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/dashboard").header("Authorization", "Bearer " + s1Token)).andExpect(status().isOk());

        // Resend temporary password invalidates old password, tests expiry & new login
        long s2DbId = objectMapper.readTree(s2Res.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/admin/students/" + s2DbId + "/resend-credentials")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailDeliveryStatus").value("SENT"));

        // Old s2TempPw is now rejected!
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier": "KUB25CSE002", "password": "%s", "captchaToken": "valid-captcha-token"}
                                """.formatted(s2TempPw)))
                .andExpect(status().isUnauthorized());

        // SMTP Failure is honestly recorded (FAILED) rather than faked
        doThrow(new MailSendException("Simulated SMTP outage")).when(mailSender).send(any(MimeMessage.class));
        mockMvc.perform(post("/api/admin/faculty/" + f1DbId + "/resend-credentials")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailDeliveryStatus").value("FAILED"))
                .andExpect(jsonPath("$.emailDeliveryError").isNotEmpty());

        // Expired temporary password rejected
        User f1User = userRepository.findByUserCodeIgnoreCase("KUB001").orElseThrow();
        String expiredTemp = "ExpiredTemp!123";
        f1User.setPasswordHash(passwordEncoder.encode(expiredTemp));
        f1User.setTempPasswordExpiresAt(LocalDateTime.now().minusMinutes(5));
        f1User.setMustChangePassword(true);
        userRepository.save(f1User);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier": "KUB001", "password": "%s", "captchaToken": "valid-captcha-token"}
                                """.formatted(expiredTemp)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("expired")));

        // Verify Account Audit Log recorded creations and resends
        mockMvc.perform(get("/api/admin/account-audits")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").isNotEmpty());
    }

    @Test
    @Order(3)
    void facultyScopedClassAccessAttendanceAndStudentIsolationWork() throws Exception {
        // Reset faculty KUB001 credentials cleanly for testing Faculty workflow
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
        doNothing().when(mailSender).send(any(MimeMessage.class));

        MvcResult facList = mockMvc.perform(get("/api/admin/faculty")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn();
        long f1DbId = objectMapper.readTree(facList.getResponse().getContentAsString()).get("content").get(0).get("id").asLong();

        mockMvc.perform(post("/api/admin/faculty/" + f1DbId + "/resend-credentials")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        ArgumentCaptor<MimeMessage> cap = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, atLeastOnce()).send(cap.capture());
        String f1Temp = extractTempPassword(cap.getValue());

        // Faculty logs in -> changes temp password
        MvcResult preLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier": "kavita.rao@kishkinda.edu.in", "password": "%s", "captchaToken": "valid-captcha-token"}
                                """.formatted(f1Temp)))
                .andExpect(status().isOk()).andReturn();
        String preTok = objectMapper.readTree(preLogin.getResponse().getContentAsString()).get("token").asText();

        String facNewPw = "FacultyPass#2026";
        MvcResult fFinal = mockMvc.perform(post("/api/auth/first-login/change-password")
                        .header("Authorization", "Bearer " + preTok)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"temporaryPassword": "%s", "newPassword": "%s", "confirmPassword": "%s"}
                                """.formatted(f1Temp, facNewPw, facNewPw)))
                .andExpect(status().isOk()).andReturn();
        String facToken = objectMapper.readTree(fFinal.getResponse().getContentAsString()).get("token").asText();

        // Faculty cannot access Admin or Student APIs, and can access Faculty dashboard
        mockMvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + facToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/dashboard").header("Authorization", "Bearer " + facToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/faculty/dashboard").header("Authorization", "Bearer " + facToken))
                .andExpect(status().isOk());


        // Admin allocates KUB001 to CS401 Sec A
        MvcResult assignRes = mockMvc.perform(post("/api/faculty-assignments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"facultyId": %d, "departmentId": %d, "semesterId": %d, "sectionId": %d, "subjectId": %d}
                                """.formatted(f1DbId, cseId, sem4Id, secAId, subId)))
                .andExpect(status().isCreated()).andReturn();
        long assignmentId = objectMapper.readTree(assignRes.getResponse().getContentAsString()).get("id").asLong();

        // Faculty marks attendance for allocated student
        JsonNode stuList = objectMapper.readTree(mockMvc.perform(get("/api/faculty/students?assignmentId=" + assignmentId)
                        .header("Authorization", "Bearer " + facToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long s1DbId = stuList.get(0).get("id").asLong();

        mockMvc.perform(post("/api/attendance/mark")
                        .header("Authorization", "Bearer " + facToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "facultyAssignmentId": %d,
                                  "sessionDate": "2026-12-12",
                                  "startTime": "09:00:00",
                                  "endTime": "10:00:00",
                                  "topic": "Spring Security",
                                  "room": "CS-101",
                                  "records": [{"studentDbId": %d, "status": "PRESENT", "remarks": "Present"}]
                                }
                                """.formatted(assignmentId, s1DbId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.presentCount").value(1));
    }

    @Test
    @Order(4)
    void adminTestEmailAndMissingSmtpHandlingWork() throws Exception {
        // Admin test email succeeds when SMTP delivers
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
        doNothing().when(mailSender).send(any(MimeMessage.class));

        mockMvc.perform(post("/api/admin/test-email")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientEmail": "dvnsabhiram071@gmail.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delivered").value(true))
                .andExpect(jsonPath("$.subject").value("SMART ATTEND Email Configuration Test"));

        // Unauthenticated or non-admin users cannot access /api/admin/test-email
        mockMvc.perform(post("/api/admin/test-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientEmail": "dvnsabhiram071@gmail.com"}
                                """))
                .andExpect(status().isUnauthorized());

        // Simulated SMTP failure returns 502 and delivered=false without exposing credentials
        doThrow(new MailSendException("SMTP connection refused")).when(mailSender).send(any(MimeMessage.class));
        mockMvc.perform(post("/api/admin/test-email")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientEmail": "dvnsabhiram071@gmail.com"}
                                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.delivered").value(false))
                .andExpect(jsonPath("$.errorMessage").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("test-smtp-secret"))));

        // Direct check of missing SMTP config on EmailService
        EmailService unconfiguredEmailService = new EmailService(
                mailSender, true, "smtp.gmail.com", 587, "", "", "", "SMART ATTEND", "http://localhost:5173"
        );
        assertThat(unconfiguredEmailService.isSmtpConfigured()).isFalse();
        assertThat(unconfiguredEmailService.testSmtpConnection().delivered()).isFalse();
        assertThat(unconfiguredEmailService.sendTestEmail("dvnsabhiram071@gmail.com", "ADMIN001").delivered()).isFalse();
    }

    @Test
    @Order(5)
    void departmentCodeValidationAndYearDeptStudentIdsWork() throws Exception {
        // Numeric/batch-style department codes like 26CSE320 must be rejected
        mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "26CSE320", "name": "Invalid CSE Code", "headName": "Dr. Test"}
                                """))
                .andExpect(status().isBadRequest());

        // Create ECE department & section
        long eceId = objectMapper.readTree(mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "ECE", "name": "Electronics and Communication Engineering", "headName": "Dr. Nair"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        long eceSecAId = objectMapper.readTree(mockMvc.perform(post("/api/sections")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "A", "departmentId": %d, "semesterId": %d, "capacity": 60}
                                """.formatted(eceId, sem4Id)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        // 2025 ECE student -> KUB25ECE001
        mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Meera Kulkarni",
                                  "email": "meera.ece@kishkinda.edu.in",
                                  "mobileNumber": "9880112291",
                                  "gender": "FEMALE",
                                  "admissionYear": 2025,
                                  "departmentId": %d,
                                  "semesterId": %d,
                                  "sectionId": %d
                                }
                                """.formatted(eceId, sem4Id, eceSecAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value("KUB25ECE001"));

        // 2026 CSE student -> KUB26CSE001 (separate sequence from 2025 CSE and 2025 ECE)
        mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Vikram Aditya",
                                  "email": "vikram.cse26@kishkinda.edu.in",
                                  "mobileNumber": "9880112292",
                                  "gender": "MALE",
                                  "admissionYear": 2026,
                                  "departmentId": %d,
                                  "semesterId": %d,
                                  "sectionId": %d
                                }
                                """.formatted(cseId, sem4Id, secAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value("KUB26CSE001"));

        // Second 2025 ECE student -> KUB25ECE002
        mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Sneha Patil",
                                  "email": "sneha.ece25@kishkinda.edu.in",
                                  "mobileNumber": "9880112293",
                                  "gender": "FEMALE",
                                  "admissionYear": 2025,
                                  "departmentId": %d,
                                  "semesterId": %d,
                                  "sectionId": %d
                                }
                                """.formatted(eceId, sem4Id, eceSecAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value("KUB25ECE002"));
    }

    @Test
    @Order(6)
    void vercelCorsPreflightAndAuthConfigAllowed() throws Exception {
        mockMvc.perform(options("/api/public/auth-config")
                        .header("Origin", "https://smart-attend-azure.vercel.app")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Content-Type,Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://smart-attend-azure.vercel.app"));

        mockMvc.perform(get("/api/public/auth-config")
                        .header("Origin", "https://smart-attend-azure.vercel.app"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://smart-attend-azure.vercel.app"))
                .andExpect(jsonPath("$.turnstileEnabled").value(true));

        mockMvc.perform(options("/api/public/auth-config")
                        .header("Origin", "https://untrusted-origin.example.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(7)
    void studentTempPasswordResendWorkflowAndFailurePreservationWork() throws Exception {
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
        doNothing().when(mailSender).send(any(MimeMessage.class));

        // Fetch existing student (Vikram Aditya - KUB26CSE001 created in Order 5)
        JsonNode stuPage = objectMapper.readTree(mockMvc.perform(get("/api/admin/students?search=KUB26CSE001")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long targetStudentId = stuPage.get("content").get(0).get("id").asLong();

        // Resend temporary password -> new 24h temp password dispatched
        mockMvc.perform(post("/api/admin/students/" + targetStudentId + "/resend-credentials")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value("KUB26CSE001"))
                .andExpect(jsonPath("$.emailDeliveryStatus").value("SENT"));

        ArgumentCaptor<MimeMessage> cap = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, atLeastOnce()).send(cap.capture());
        String latestTempPw = extractTempPassword(cap.getValue());

        // Resent temporary password works for login and forces first-login password change
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier": "KUB26CSE001", "password": "%s", "captchaToken": "valid-captcha-token"}
                                """.formatted(latestTempPw)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresPasswordChange").value(true));

        // Simulate provider failure on resend -> student stays preserved and failure is recorded honestly
        doThrow(new MailSendException("Provider HTTP 403 rejected")).when(mailSender).send(any(MimeMessage.class));
        mockMvc.perform(post("/api/admin/students/" + targetStudentId + "/resend-credentials")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value("KUB26CSE001"))
                .andExpect(jsonPath("$.emailDeliveryStatus").value("FAILED"))
                .andExpect(jsonPath("$.emailDeliveryError").isNotEmpty());
    }
}
