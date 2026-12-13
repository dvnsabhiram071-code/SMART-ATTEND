package com.kishkinda.smartattend.dto;

import com.kishkinda.smartattend.entity.Enums.AccountStatus;
import com.kishkinda.smartattend.entity.Enums.EmailDeliveryStatus;
import com.kishkinda.smartattend.entity.Enums.EnrollmentStatus;
import com.kishkinda.smartattend.entity.Enums.Gender;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class PeopleDtos {
    private PeopleDtos() {}

    public record StudentDto(
            Long id,
            Long userId,
            String studentId,
            String fullName,
            String email,
            String mobileNumber,
            Gender gender,
            LocalDate dateOfBirth,
            Integer admissionYear,
            Long departmentId,
            String departmentCode,
            String departmentName,
            Long semesterId,
            Integer semesterNumber,
            String semesterName,
            Long sectionId,
            String sectionName,
            String address,
            AccountStatus accountStatus,
            boolean mustChangePassword,
            LocalDateTime tempPasswordExpiresAt,
            EmailDeliveryStatus emailDeliveryStatus,
            String emailDeliveryError,
            Double attendancePercentage,
            LocalDateTime createdAt
    ) {}

    public record CreateStudentRequest(
            @NotBlank(message = "Full name is required") String fullName,
            @NotBlank(message = "Email is required") @Email String email,
            @NotBlank(message = "Mobile number is required") String mobileNumber,
            @NotNull(message = "Gender is required") Gender gender,
            LocalDate dateOfBirth,
            @NotNull(message = "Admission year is required") Integer admissionYear,
            @NotNull(message = "Department is required") Long departmentId,
            @NotNull(message = "Semester is required") Long semesterId,
            @NotNull(message = "Section is required") Long sectionId,
            String address,
            String institutionSubdomain
    ) {}

    public record UpdateStudentRequest(
            @NotBlank String fullName,
            @NotBlank String mobileNumber,
            @NotNull Gender gender,
            LocalDate dateOfBirth,
            @NotNull Long departmentId,
            @NotNull Long semesterId,
            @NotNull Long sectionId,
            String address
    ) {}

    public record PromoteStudentRequest(
            @NotNull Long targetSemesterId,
            @NotNull Long targetSectionId,
            Long academicYearId,
            String notes
    ) {}

    public record TransferSectionRequest(
            @NotNull Long targetSectionId,
            String notes
    ) {}

    public record FacultyDto(
            Long id,
            Long userId,
            String facultyId,
            String fullName,
            String email,
            String mobileNumber,
            Long departmentId,
            String departmentCode,
            String departmentName,
            String designation,
            String qualification,
            LocalDate joinedDate,
            AccountStatus accountStatus,
            boolean mustChangePassword,
            LocalDateTime tempPasswordExpiresAt,
            EmailDeliveryStatus emailDeliveryStatus,
            String emailDeliveryError,
            Integer assignedSubjectsCount,
            LocalDateTime createdAt
    ) {}

    public record CreateFacultyRequest(
            @NotBlank(message = "Full name is required") String fullName,
            @NotBlank(message = "Email is required") @Email String email,
            @NotBlank(message = "Mobile number is required") String mobileNumber,
            @NotNull(message = "Department is required") Long departmentId,
            @NotBlank(message = "Designation is required") String designation,
            String qualification,
            LocalDate joinedDate,
            String institutionSubdomain
    ) {}

    public record UpdateFacultyRequest(
            @NotBlank String fullName,
            @NotBlank String mobileNumber,
            @NotNull Long departmentId,
            @NotBlank String designation,
            String qualification
    ) {}

    public record FacultyAssignmentDto(
            Long id,
            Long facultyId,
            String facultyCode,
            String facultyName,
            Long departmentId,
            String departmentCode,
            Long semesterId,
            Integer semesterNumber,
            Long sectionId,
            String sectionName,
            Long subjectId,
            String subjectCode,
            String subjectName,
            Long academicYearId,
            String academicYearLabel,
            boolean active,
            LocalDateTime assignedAt
    ) {}

    public record FacultyAssignmentRequest(
            @NotNull Long facultyId,
            @NotNull Long departmentId,
            @NotNull Long semesterId,
            @NotNull Long sectionId,
            @NotNull Long subjectId,
            Long academicYearId
    ) {}

    public record StudentEnrollmentDto(
            Long id,
            Long studentDbId,
            String studentId,
            String studentName,
            Long departmentId,
            String departmentCode,
            Long semesterId,
            Integer semesterNumber,
            Long sectionId,
            String sectionName,
            Long academicYearId,
            String academicYearLabel,
            EnrollmentStatus status,
            LocalDateTime enrolledAt,
            String notes
    ) {}

    public record StudentEnrollmentRequest(
            @NotNull Long studentDbId,
            @NotNull Long departmentId,
            @NotNull Long semesterId,
            @NotNull Long sectionId,
            Long academicYearId,
            String notes
    ) {}
}
