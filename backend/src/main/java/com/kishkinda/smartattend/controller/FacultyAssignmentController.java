package com.kishkinda.smartattend.controller;

import com.kishkinda.smartattend.dto.PeopleDtos.FacultyAssignmentDto;
import com.kishkinda.smartattend.dto.PeopleDtos.FacultyAssignmentRequest;
import com.kishkinda.smartattend.entity.Enums.Role;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.kishkinda.smartattend.service.FacultyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/faculty-assignments")
public class FacultyAssignmentController {
    private final FacultyService facultyService;

    public FacultyAssignmentController(FacultyService facultyService) {
        this.facultyService = facultyService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    public ResponseEntity<List<FacultyAssignmentDto>> list(
            @RequestParam(required = false) Long facultyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Long effectiveFacultyId = facultyId;
        if (principal.getRole() == Role.FACULTY) {
            effectiveFacultyId = facultyService.getFacultyEntityByUserId(principal.getId()).getId();
        }
        return ResponseEntity.ok(facultyService.getAllAssignments(effectiveFacultyId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FacultyAssignmentDto> create(@Valid @RequestBody FacultyAssignmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(facultyService.createAssignment(request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        facultyService.deleteAssignment(id);
        return ResponseEntity.noContent().build();
    }
}
