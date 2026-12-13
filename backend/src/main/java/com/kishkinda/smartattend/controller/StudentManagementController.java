package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.PeopleDtos.*;
import com.kishkinda.smartattend.entity.Enums.AccountStatus;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.StudentService;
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
@RequestMapping("/api/admin/students")
@PreAuthorize("hasRole('ADMIN')")
public class StudentManagementController {
    private final StudentService studentService;

    public StudentManagementController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public ResponseEntity<Page<StudentDto>> list(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long semesterId,
            @RequestParam(required = false) Long sectionId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(studentService.searchStudents(departmentId, semesterId, sectionId, search, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<StudentDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(studentService.getStudentById(id));
    }

    @PostMapping
    public ResponseEntity<StudentDto> create(
            @Valid @RequestBody CreateStudentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(studentService.createStudent(request, principal.getUserCode()));
    }

    @PostMapping("/{id}/resend-credentials")
    public ResponseEntity<StudentDto> resendCredentials(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(studentService.resendTemporaryPassword(id, principal.getUserCode()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<StudentDto> update(@PathVariable Long id, @Valid @RequestBody UpdateStudentRequest request) {
        return ResponseEntity.ok(studentService.updateStudent(id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<StudentDto> updateStatus(
            @PathVariable Long id,
            @RequestParam AccountStatus status,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(studentService.updateAccountStatus(id, status, principal.getUserCode()));
    }

    @PostMapping("/{id}/promote")
    public ResponseEntity<StudentDto> promote(@PathVariable Long id, @Valid @RequestBody PromoteStudentRequest request) {
        return ResponseEntity.ok(studentService.promoteStudent(id, request));
    }

    @PostMapping("/{id}/transfer")
    public ResponseEntity<StudentDto> transfer(@PathVariable Long id, @Valid @RequestBody TransferSectionRequest request) {
        return ResponseEntity.ok(studentService.transferSection(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        studentService.deleteStudent(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/import")
    public ResponseEntity<Map<String, Object>> importExcel(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(studentService.importStudentsFromExcel(file, principal.getUserCode()));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportExcel() {
        byte[] bytes = studentService.exportStudentsToExcel();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=smartattend-students.xlsx")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }
}
