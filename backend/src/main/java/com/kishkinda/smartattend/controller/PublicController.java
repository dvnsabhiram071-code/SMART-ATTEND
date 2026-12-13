package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AuthDtos.ApiMessageResponse;
import com.kishkinda.smartattend.dto.OperationsDtos.ContactRequest;
import com.kishkinda.smartattend.entity.ContactMessage;
import com.kishkinda.smartattend.repository.*;
import com.kishkinda.smartattend.security.CaptchaVerifier;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicController {
    private final ContactMessageRepository contactRepository;
    private final DepartmentRepository departmentRepository;
    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;
    private final CaptchaVerifier captchaVerificationService;

    public PublicController(
            ContactMessageRepository contactRepository,
            DepartmentRepository departmentRepository,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            CaptchaVerifier captchaVerificationService) {
        this.contactRepository = contactRepository;
        this.departmentRepository = departmentRepository;
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.captchaVerificationService = captchaVerificationService;
    }

    @PostMapping("/contact")
    public ResponseEntity<ApiMessageResponse> submitContact(@Valid @RequestBody ContactRequest request) {
        ContactMessage cm = new ContactMessage();
        cm.setName(request.name().trim());
        cm.setEmail(request.email().trim());
        cm.setSubject(request.subject().trim());
        cm.setMessage(request.message().trim());
        contactRepository.save(cm);
        return ResponseEntity.ok(new ApiMessageResponse(true,
                "Thank you for contacting SMART ATTEND support. Our team will reply shortly."));
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> stats() {
        return ResponseEntity.ok(Map.of(
                "institution", "Kishkinda University, Ballari",
                "departments", departmentRepository.count(),
                "students", studentRepository.count(),
                "faculty", facultyRepository.count()
        ));
    }

    @GetMapping("/auth-config")
    public ResponseEntity<Map<String, Object>> authConfig() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("turnstileEnabled", captchaVerificationService.isConfigured());
        config.put("turnstileSiteKey", captchaVerificationService.getSiteKey());
        return ResponseEntity.ok(config);
    }

    @GetMapping("/institution")
    public ResponseEntity<Map<String, Object>> resolveInstitution(@RequestParam(required = false) String subdomain) {
        String sub = StringUtils.hasText(subdomain) ? subdomain.trim().toLowerCase() : "";
        boolean isKishkinda = "kishkindauniversity".equals(sub) || "kub".equals(sub);

        String displayName;
        String location;
        if (!StringUtils.hasText(sub) || isKishkinda) {
            displayName = "Kishkinda University";
            location = "Ballari";
        } else {
            displayName = formatSubdomainTitle(sub);
            location = "SMART ATTEND Portal";
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("subdomain", sub);
        result.put("displayName", displayName);
        result.put("location", location);
        result.put("isKishkinda", isKishkinda || !StringUtils.hasText(sub));
        result.put("portalUrl", StringUtils.hasText(sub) ? "https://" + sub + ".smartattend.com" : "");
        return ResponseEntity.ok(result);
    }

    private String formatSubdomainTitle(String sub) {
        String[] parts = sub.split("-");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }
}
