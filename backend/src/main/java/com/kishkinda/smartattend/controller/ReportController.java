package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AnalyticsDtos.ReportSummaryDto;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/daily")
    public ResponseEntity<ReportSummaryDto> daily(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long departmentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reportService.generateReport("DAILY", date, null, null, departmentId, null, principal));
    }

    @GetMapping("/monthly")
    public ResponseEntity<ReportSummaryDto> monthly(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long departmentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reportService.generateReport("MONTHLY", null, year, month, departmentId, null, principal));
    }

    @GetMapping("/student")
    public ResponseEntity<ReportSummaryDto> studentReport(
            @RequestParam(required = false) Long departmentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reportService.generateReport("STUDENT", null, null, null, departmentId, null, principal));
    }

    @GetMapping("/faculty")
    public ResponseEntity<ReportSummaryDto> facultyReport(
            @RequestParam(required = false) Long departmentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reportService.generateReport("FACULTY", null, null, null, departmentId, null, principal));
    }

    @GetMapping("/generate")
    public ResponseEntity<ReportSummaryDto> generate(
            @RequestParam(defaultValue = "DAILY") String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long subjectId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reportService.generateReport(type, date, year, month, departmentId, subjectId, principal));
    }

    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exportPdf(
            @RequestParam(defaultValue = "STUDENT") String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long subjectId,
            @AuthenticationPrincipal UserPrincipal principal) {
        byte[] bytes = reportService.exportPdf(type, date, year, month, departmentId, subjectId, principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=smartattend-" + type.toLowerCase() + "-report.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam(defaultValue = "STUDENT") String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long subjectId,
            @AuthenticationPrincipal UserPrincipal principal) {
        byte[] bytes = reportService.exportExcel(type, date, year, month, departmentId, subjectId, principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=smartattend-" + type.toLowerCase() + "-report.xlsx")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }
}
