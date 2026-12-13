package com.kishkinda.smartattend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kishkinda.smartattend.dto.AnalyticsDtos.*;
import com.kishkinda.smartattend.entity.Enums.Role;
import com.kishkinda.smartattend.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.*;

@Service
public class GroqAIService {
    private static final Logger log = LoggerFactory.getLogger(GroqAIService.class);

    private final DashboardService dashboardService;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final String groqApiKey;
    private final String groqApiUrl;
    private final String groqModel;

    public GroqAIService(
            DashboardService dashboardService,
            ObjectMapper objectMapper,
            @Value("${app.groq.api-key:}") String groqApiKey,
            @Value("${app.groq.api-url:https://api.groq.com/openai/v1/chat/completions}") String groqApiUrl,
            @Value("${app.groq.model:openai/gpt-oss-120b}") String groqModel) {
        this.dashboardService = dashboardService;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.create();
        this.groqApiKey = groqApiKey;
        this.groqApiUrl = groqApiUrl;
        this.groqModel = groqModel;
    }

    public AiAskResponse askAssistant(AiAskRequest request, UserPrincipal actor) {
        Object verifiedMetrics = computeVerifiedMetricsForRole(actor);
        String question = StringUtils.hasText(request.question())
                ? request.question().trim()
                : "Provide a clear summary of my attendance insights.";

        String systemPrompt = buildSystemPrompt(actor.getRole());
        String userPrompt = "Verified University Attendance Metrics (JSON, authoritative source of truth):\n"
                + toJsonSafe(verifiedMetrics)
                + "\n\nUser Question: " + question;

        GroqCallResult result = callGroqWithFallback(systemPrompt, userPrompt);
        boolean live = result != null;
        String answer = live ? result.text() : buildDeterministicFallbackAnswer(actor.getRole(), verifiedMetrics, question);
        String usedModel = live ? result.model() : groqModel;
        return new AiAskResponse(answer, actor.getRole().name(), usedModel, live, verifiedMetrics);
    }

    public AiInsightsDto getAttendanceInsights(UserPrincipal actor) {
        Object verifiedMetrics = computeVerifiedMetricsForRole(actor);
        String systemPrompt = buildSystemPrompt(actor.getRole());
        String prompt = "Based ONLY on these verified metrics, give a crisp 3-sentence executive summary followed by 3 bullet recommendations.\n"
                + toJsonSafe(verifiedMetrics);

        GroqCallResult result = callGroqWithFallback(systemPrompt, prompt);
        boolean live = result != null;
        String aiText = live ? result.text() : buildDeterministicFallbackAnswer(actor.getRole(), verifiedMetrics, "summary");

        List<String> highlights = extractHighlights(actor.getRole(), verifiedMetrics);
        List<String> recommendations = extractRecommendations(actor.getRole(), verifiedMetrics);
        return new AiInsightsDto(aiText, highlights, recommendations, live, verifiedMetrics);
    }

    private Object computeVerifiedMetricsForRole(UserPrincipal actor) {
        return switch (actor.getRole()) {
            case ADMIN -> dashboardService.getAdminDashboard(null);
            case FACULTY -> dashboardService.getFacultyDashboard(actor);
            case STUDENT -> dashboardService.getStudentDashboard(actor);
        };
    }

    private String buildSystemPrompt(Role role) {
        String scope = switch (role) {
            case ADMIN -> "You are the SMART ATTEND University Analytics Assistant for Kishkinda University, Ballari Admin. Analyze university-wide department, semester, and low-attendance metrics.";
            case FACULTY -> "You are the SMART ATTEND Faculty Teaching Assistant for Kishkinda University, Ballari. Only discuss the faculty member's own assigned classes, sessions, and students.";
            case STUDENT -> "You are the SMART ATTEND Student Academic Advisor for Kishkinda University, Ballari. Only discuss this student's own attendance records, subject percentages, and exact classes needed to reach 75%.";
        };
        return scope + " CRITICAL RULE: Use ONLY the numbers in the provided Verified Metrics JSON. Never invent, estimate, or alter any attendance percentage or count. Be concise, clear, and helpful.";
    }

    private record GroqCallResult(String text, String model) {}

    private GroqCallResult callGroqWithFallback(String systemPrompt, String userPrompt) {
        if (!StringUtils.hasText(groqApiKey)) {
            return null;
        }
        LinkedHashSet<String> candidates = new LinkedHashSet<>();
        if (StringUtils.hasText(groqModel)) candidates.add(groqModel.trim());
        candidates.add("openai/gpt-oss-120b");
        candidates.add("openai/gpt-oss-20b");
        candidates.add("qwen/qwen3.8-27b");

        for (String candidateModel : candidates) {
            String reply = callGroqModel(candidateModel, systemPrompt, userPrompt);
            if (StringUtils.hasText(reply)) {
                return new GroqCallResult(reply, candidateModel);
            }
        }
        return null;
    }

    private String callGroqModel(String modelName, String systemPrompt, String userPrompt) {
        try {
            Map<String, Object> payload = Map.of(
                    "model", modelName,
                    "temperature", 0.2,
                    "max_tokens", 500,
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userPrompt)
                    )
            );

            String responseBody = restClient.post()
                    .uri(groqApiUrl)
                    .header("Authorization", "Bearer " + groqApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choices = root.path("choices");
            if (choices.isArray() && !choices.isEmpty()) {
                return choices.get(0).path("message").path("content").asText();
            }
        } catch (Exception ex) {
            log.warn("Groq API call failed for model {}, trying next fallback: {}", modelName, ex.getMessage());
        }
        return null;
    }

    private String buildDeterministicFallbackAnswer(Role role, Object metrics, String question) {
        if (role == Role.STUDENT && metrics instanceof StudentDashboardDto s) {
            SubjectAttendanceSummary lowest = s.subjectSummaries().stream()
                    .min(Comparator.comparingDouble(SubjectAttendanceSummary::percentage))
                    .orElse(null);
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("Your overall attendance at Kishkinda University is %.2f%% (%d present out of %d conducted classes). ",
                    s.overallPercentage(), s.presentClasses(), s.totalClasses()));
            if (s.belowThreshold()) {
                sb.append(String.format("You are currently below the %.0f%% threshold and need to attend %d consecutive classes to reach %.0f%%. ",
                        s.threshold(), s.classesNeededFor75(), s.threshold()));
            } else {
                sb.append(String.format("You are safely above the %.0f%% requirement. ", s.threshold()));
            }
            if (lowest != null) {
                sb.append(String.format("Your lowest subject is %s (%s) at %.2f%% (%d/%d).",
                        lowest.subjectName(), lowest.subjectCode(), lowest.percentage(), lowest.present(), lowest.total()));
            }
            return sb.toString();
        }
        if (role == Role.FACULTY && metrics instanceof FacultyDashboardDto f) {
            return String.format("Hello %s (%s). You are assigned %d subjects across %d sections, with %d completed sessions and an average class attendance of %.2f%%.",
                    f.fullName(), f.facultyId(), f.assignedSubjectsCount(), f.assignedSectionsCount(),
                    f.completedSessionsCount(), f.averageClassAttendance());
        }
        if (role == Role.ADMIN && metrics instanceof AdminDashboardDto a) {
            return String.format("University Overview (%s): %d students across %d departments with %.2f%% overall attendance. Currently %d students are below the %.0f%% threshold.",
                    a.activeAcademicYear(), a.totalStudents(), a.totalDepartments(),
                    a.overallAttendancePercentage(), a.studentsBelowThreshold(), a.threshold());
        }
        return "Verified attendance metrics loaded.";
    }

    private List<String> extractHighlights(Role role, Object metrics) {
        if (role == Role.ADMIN && metrics instanceof AdminDashboardDto a) {
            return List.of(
                    "Overall Attendance: " + a.overallAttendancePercentage() + "%",
                    "Students Below " + (int) a.threshold() + "%: " + a.studentsBelowThreshold(),
                    "Today's Present / Absent: " + a.todayPresent() + " / " + a.todayAbsent()
            );
        }
        if (role == Role.FACULTY && metrics instanceof FacultyDashboardDto f) {
            return List.of(
                    "Assigned Subjects: " + f.assignedSubjectsCount(),
                    "Average Class Attendance: " + f.averageClassAttendance() + "%",
                    "Today's Pending Sessions: " + f.pendingTodayCount()
            );
        }
        if (role == Role.STUDENT && metrics instanceof StudentDashboardDto s) {
            return List.of(
                    "Overall Attendance: " + s.overallPercentage() + "%",
                    "Classes Attended: " + s.presentClasses() + " / " + s.totalClasses(),
                    s.belowThreshold() ? "Classes needed for 75%: " + s.classesNeededFor75() : "Threshold Status: Eligible (>= 75%)"
            );
        }
        return List.of();
    }

    private List<String> extractRecommendations(Role role, Object metrics) {
        if (role == Role.STUDENT && metrics instanceof StudentDashboardDto s) {
            List<String> recs = new ArrayList<>();
            s.subjectSummaries().stream().filter(SubjectAttendanceSummary::belowThreshold)
                    .forEach(sub -> recs.add("Prioritize " + sub.subjectName() + " (" + sub.percentage()
                            + "%): attend " + sub.classesNeededFor75() + " more classes to reach 75%."));
            if (recs.isEmpty()) recs.add("Maintain your consistent attendance across all enrolled subjects.");
            return recs;
        }
        if (role == Role.ADMIN && metrics instanceof AdminDashboardDto a) {
            return List.of(
                    "Send automated attendance alerts to the " + a.studentsBelowThreshold() + " students below " + (int) a.threshold() + "%.",
                    "Review department comparison metrics and schedule faculty advisor check-ins for underperforming sections.",
                    "Encourage QR-based live attendance to reduce manual marking delays."
            );
        }
        return List.of("Review recent absent student lists and notify students approaching the 75% threshold.");
    }

    private String toJsonSafe(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
