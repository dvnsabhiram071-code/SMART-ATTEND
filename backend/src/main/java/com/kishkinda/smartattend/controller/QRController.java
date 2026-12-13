package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.OperationsDtos.QrScanRequest;
import com.kishkinda.smartattend.dto.OperationsDtos.QrSessionDto;
import com.kishkinda.smartattend.dto.OperationsDtos.QrStartRequest;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.QRService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/qr")
public class QRController {
    private final QRService qrService;

    public QRController(QRService qrService) {
        this.qrService = qrService;
    }

    @PostMapping("/start")
    @PreAuthorize("hasRole('FACULTY')")
    public ResponseEntity<QrSessionDto> start(
            @Valid @RequestBody QrStartRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(qrService.startQrSession(request, principal));
    }

    @GetMapping("/sessions")
    @PreAuthorize("hasRole('FACULTY')")
    public ResponseEntity<List<QrSessionDto>> mySessions(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(qrService.getFacultyQrSessions(principal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('FACULTY', 'ADMIN')")
    public ResponseEntity<QrSessionDto> getSession(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(qrService.getQrSession(id, principal));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('FACULTY', 'ADMIN')")
    public ResponseEntity<QrSessionDto> close(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(qrService.closeQrSession(id, principal));
    }

    @PostMapping("/scan")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Map<String, Object>> scan(
            @Valid @RequestBody QrScanRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok(qrService.scanQr(request, principal, httpRequest));
    }
}
