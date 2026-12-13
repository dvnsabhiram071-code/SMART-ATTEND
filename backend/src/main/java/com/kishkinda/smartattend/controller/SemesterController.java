package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AcademicDtos.SemesterDto;
import com.kishkinda.smartattend.dto.AcademicDtos.SemesterRequest;
import com.kishkinda.smartattend.service.AcademicService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/semesters")
public class SemesterController {
    private final AcademicService academicService;

    public SemesterController(AcademicService academicService) {
        this.academicService = academicService;
    }

    @GetMapping
    public ResponseEntity<List<SemesterDto>> list() {
        return ResponseEntity.ok(academicService.getAllSemesters());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SemesterDto> create(@Valid @RequestBody SemesterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(academicService.createSemester(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SemesterDto> update(@PathVariable Long id, @Valid @RequestBody SemesterRequest request) {
        return ResponseEntity.ok(academicService.updateSemester(id, request));
    }
}
