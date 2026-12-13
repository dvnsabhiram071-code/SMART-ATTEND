package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AcademicDtos.SubjectDto;
import com.kishkinda.smartattend.dto.AcademicDtos.SubjectRequest;
import com.kishkinda.smartattend.service.AcademicService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/subjects")
public class SubjectController {
    private final AcademicService academicService;

    public SubjectController(AcademicService academicService) {
        this.academicService = academicService;
    }

    @GetMapping
    public ResponseEntity<List<SubjectDto>> list(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long semesterId) {
        return ResponseEntity.ok(academicService.getSubjects(departmentId, semesterId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SubjectDto> create(@Valid @RequestBody SubjectRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(academicService.createSubject(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SubjectDto> update(@PathVariable Long id, @Valid @RequestBody SubjectRequest request) {
        return ResponseEntity.ok(academicService.updateSubject(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        academicService.deleteSubject(id);
        return ResponseEntity.noContent().build();
    }
}
