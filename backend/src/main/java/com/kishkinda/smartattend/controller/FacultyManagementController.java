package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.PeopleDtos.*;
import com.kishkinda.smartattend.entity.Enums.AccountStatus;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.FacultyService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/faculty")
@PreAuthorize("hasRole('ADMIN')")
public class FacultyManagementController {
    private final FacultyService facultyService;

    public FacultyManagementController(FacultyService facultyService) {
        this.facultyService = facultyService;
    }

    @GetMapping
    public ResponseEntity<Page<FacultyDto>> list(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(facultyService.searchFaculty(departmentId, search, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FacultyDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(facultyService.getFacultyById(id));
    }

    @PostMapping
    public ResponseEntity<FacultyDto> create(
            @Valid @RequestBody CreateFacultyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(facultyService.createFaculty(request, principal.getUserCode()));
    }

    @PostMapping("/{id}/resend-credentials")
    public ResponseEntity<FacultyDto> resendCredentials(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(facultyService.resendTemporaryPassword(id, principal.getUserCode()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<FacultyDto> update(@PathVariable Long id, @Valid @RequestBody UpdateFacultyRequest request) {
        return ResponseEntity.ok(facultyService.updateFaculty(id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<FacultyDto> updateStatus(
            @PathVariable Long id,
            @RequestParam AccountStatus status,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(facultyService.updateAccountStatus(id, status, principal.getUserCode()));
    }

    @PostMapping("/import")
    public ResponseEntity<Map<String, Object>> importExcel(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(facultyService.importFacultyFromExcel(file, principal.getUserCode()));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportExcel() {
        byte[] bytes = facultyService.exportFacultyToExcel();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=smartattend-faculty.xlsx")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }
}
