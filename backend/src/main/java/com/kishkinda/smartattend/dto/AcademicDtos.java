package com.kishkinda.smartattend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public final class AcademicDtos {
    private AcademicDtos() {}

    public record DepartmentDto(Long id, String code, String name, String description, String headName, boolean active) {}
    public record DepartmentRequest(
            @NotBlank(message = "Department code is required") String code,
            @NotBlank(message = "Department name is required") String name,
            String description,
            String headName,
            Boolean active
    ) {}

    public record AcademicYearDto(Long id, String yearLabel, LocalDate startDate, LocalDate endDate, boolean active) {}
    public record AcademicYearRequest(
            @NotBlank(message = "Year label is required") String yearLabel,
            @NotNull(message = "Start date is required") LocalDate startDate,
            @NotNull(message = "End date is required") LocalDate endDate,
            Boolean active
    ) {}

    public record SemesterDto(Long id, Integer semesterNumber, String name, boolean active) {}
    public record SemesterRequest(
            @NotNull @Min(1) @Max(8) Integer semesterNumber,
            @NotBlank String name,
            Boolean active
    ) {}

    public record SectionDto(Long id, String name, Long departmentId, String departmentCode, String departmentName,
                             Long semesterId, Integer semesterNumber, String semesterName, Integer capacity, boolean active) {}
    public record SectionRequest(
            @NotBlank(message = "Section name is required") String name,
            @NotNull(message = "Department is required") Long departmentId,
            @NotNull(message = "Semester is required") Long semesterId,
            Integer capacity,
            Boolean active
    ) {}

    public record SubjectDto(Long id, String subjectCode, String name, Integer credits, Long departmentId,
                             String departmentCode, String departmentName, Long semesterId,
                             Integer semesterNumber, String description, boolean active) {}
    public record SubjectRequest(
            @NotBlank(message = "Subject code is required") String subjectCode,
            @NotBlank(message = "Subject name is required") String name,
            Integer credits,
            @NotNull(message = "Department is required") Long departmentId,
            @NotNull(message = "Semester is required") Long semesterId,
            String description,
            Boolean active
    ) {}
}
