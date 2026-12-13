package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.PeopleDtos.StudentEnrollmentDto;
import com.kishkinda.smartattend.dto.PeopleDtos.StudentEnrollmentRequest;
import com.kishkinda.smartattend.service.StudentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/student-enrollments")
@PreAuthorize("hasRole('ADMIN')")
public class StudentEnrollmentController {
    private final StudentService studentService;

    public StudentEnrollmentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public ResponseEntity<List<StudentEnrollmentDto>> list(@RequestParam(required = false) Long studentDbId) {
        return ResponseEntity.ok(studentService.getAllEnrollments(studentDbId));
    }

    @PostMapping
    public ResponseEntity<StudentEnrollmentDto> enroll(@Valid @RequestBody StudentEnrollmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(studentService.enrollStudent(request));
    }
}
