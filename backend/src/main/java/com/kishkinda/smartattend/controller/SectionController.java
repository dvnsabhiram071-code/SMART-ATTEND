package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AcademicDtos.SectionDto;
import com.kishkinda.smartattend.dto.AcademicDtos.SectionRequest;
import com.kishkinda.smartattend.service.AcademicService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sections")
public class SectionController {
    private final AcademicService academicService;

    public SectionController(AcademicService academicService) {
        this.academicService = academicService;
    }

    @GetMapping
    public ResponseEntity<List<SectionDto>> list(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long semesterId) {
        return ResponseEntity.ok(academicService.getSections(departmentId, semesterId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SectionDto> create(@Valid @RequestBody SectionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(academicService.createSection(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SectionDto> update(@PathVariable Long id, @Valid @RequestBody SectionRequest request) {
        return ResponseEntity.ok(academicService.updateSection(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        academicService.deleteSection(id);
        return ResponseEntity.noContent().build();
    }
}
