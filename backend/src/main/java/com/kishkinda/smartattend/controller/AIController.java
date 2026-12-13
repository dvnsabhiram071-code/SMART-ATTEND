package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AnalyticsDtos.AiAskRequest;
import com.kishkinda.smartattend.dto.AnalyticsDtos.AiAskResponse;
import com.kishkinda.smartattend.dto.AnalyticsDtos.AiInsightsDto;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.GroqAIService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AIController {
    private final GroqAIService groqAIService;

    public AIController(GroqAIService groqAIService) {
        this.groqAIService = groqAIService;
    }

    @PostMapping("/ask")
    public ResponseEntity<AiAskResponse> ask(
            @RequestBody AiAskRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(groqAIService.askAssistant(request, principal));
    }

    @GetMapping("/attendance-insights")
    public ResponseEntity<AiInsightsDto> insights(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(groqAIService.getAttendanceInsights(principal));
    }
}
