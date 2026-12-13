package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.AcademicDtos.AcademicYearDto;
import com.kishkinda.smartattend.dto.AcademicDtos.AcademicYearRequest;
import com.kishkinda.smartattend.service.AcademicService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/academic-years")
public class AcademicYearController {
    private final AcademicService academicService;

    public AcademicYearController(AcademicService academicService) {
        this.academicService = academicService;
    }

    @GetMapping
    public ResponseEntity<List<AcademicYearDto>> list() {
        return ResponseEntity.ok(academicService.getAllAcademicYears());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AcademicYearDto> create(@Valid @RequestBody AcademicYearRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(academicService.createAcademicYear(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AcademicYearDto> update(@PathVariable Long id, @Valid @RequestBody AcademicYearRequest request) {
        return ResponseEntity.ok(academicService.updateAcademicYear(id, request));
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AcademicYearDto> activate(@PathVariable Long id) {
        return ResponseEntity.ok(academicService.activateAcademicYear(id));
    }
}
