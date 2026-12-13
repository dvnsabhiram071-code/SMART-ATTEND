package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.dto.AnalyticsDtos.ReportRowDto;
import com.kishkinda.smartattend.dto.AnalyticsDtos.ReportSummaryDto;
import com.kishkinda.smartattend.entity.*;
import com.kishkinda.smartattend.entity.Enums.AttendanceStatus;
import com.kishkinda.smartattend.entity.Enums.Role;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.AttendanceRepository;
import com.kishkinda.smartattend.repository.FacultyRepository;
import com.kishkinda.smartattend.repository.StudentRepository;
import com.kishkinda.smartattend.security.UserPrincipal;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ReportService {
    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;

    public ReportService(
            AttendanceRepository attendanceRepository,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository) {
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
    }

    @Transactional(readOnly = true)
    public ReportSummaryDto generateReport(String reportType, LocalDate date, Integer year, Integer month,
                                           Long departmentId, Long subjectId, UserPrincipal actor) {
        List<Attendance> scoped = loadScopedAttendance(actor, date, year, month, departmentId, subjectId, reportType);

        Map<String, List<Attendance>> grouped = switch (reportType.toUpperCase()) {
            case "STUDENT", "LOW_ATTENDANCE" -> scoped.stream().collect(Collectors.groupingBy(
                    a -> a.getStudent().getStudentId() + "|" + a.getStudent().getFullName() + "|"
                            + a.getStudent().getDepartment().getCode() + " Sem " + a.getStudent().getCurrentSemester().getSemesterNumber()));
            case "FACULTY" -> scoped.stream().collect(Collectors.groupingBy(
                    a -> a.getClassSession().getFacultyAssignment().getFaculty().getFacultyId() + "|"
                            + a.getClassSession().getFacultyAssignment().getFaculty().getFullName() + "|"
                            + a.getClassSession().getFacultyAssignment().getDepartment().getCode()));
            case "SUBJECT" -> scoped.stream().collect(Collectors.groupingBy(
                    a -> a.getClassSession().getFacultyAssignment().getSubject().getSubjectCode() + "|"
                            + a.getClassSession().getFacultyAssignment().getSubject().getName() + "|"
                            + a.getClassSession().getFacultyAssignment().getDepartment().getCode()));
            case "SECTION" -> scoped.stream().collect(Collectors.groupingBy(
                    a -> a.getClassSession().getFacultyAssignment().getDepartment().getCode() + "-S"
                            + a.getClassSession().getFacultyAssignment().getSemester().getSemesterNumber() + "-"
                            + a.getClassSession().getFacultyAssignment().getSection().getName() + "|Section "
                            + a.getClassSession().getFacultyAssignment().getSection().getName() + "|"
                            + a.getClassSession().getFacultyAssignment().getDepartment().getName()));
            case "DEPARTMENT" -> scoped.stream().collect(Collectors.groupingBy(
                    a -> a.getClassSession().getFacultyAssignment().getDepartment().getCode() + "|"
                            + a.getClassSession().getFacultyAssignment().getDepartment().getName() + "|Department"));
            case "ABSENT" -> scoped.stream()
                    .filter(a -> a.getStatus() == AttendanceStatus.ABSENT)
                    .collect(Collectors.groupingBy(
                            a -> a.getStudent().getStudentId() + "|" + a.getStudent().getFullName() + "|"
                                    + a.getClassSession().getFacultyAssignment().getSubject().getName()));
            default -> scoped.stream().collect(Collectors.groupingBy(
                    a -> a.getClassSession().getSessionDate().toString() + "|"
                            + a.getClassSession().getFacultyAssignment().getSubject().getName() + "|"
                            + a.getClassSession().getFacultyAssignment().getDepartment().getCode() + " Sec "
                            + a.getClassSession().getFacultyAssignment().getSection().getName()));
        };

        List<ReportRowDto> rows = new ArrayList<>();
        long totalPresent = 0;
        long totalAbsent = 0;

        for (Map.Entry<String, List<Attendance>> entry : grouped.entrySet()) {
            String[] parts = entry.getKey().split("\\|", -1);
            List<Attendance> list = entry.getValue();
            long present = list.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE).count();
            long absent = list.stream().filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count();
            long total = list.size();
            double pct = total == 0 ? 0.0 : Math.round((present * 10000.0 / total)) / 100.0;
            if ("LOW_ATTENDANCE".equalsIgnoreCase(reportType) && pct >= 75.0) continue;
            totalPresent += present;
            totalAbsent += absent;
            rows.add(new ReportRowDto(
                    parts[0],
                    parts.length > 1 ? parts[1] : "",
                    parts.length > 2 ? parts[2] : "",
                    reportType.toUpperCase(),
                    present, absent, total, pct,
                    pct >= 75.0 ? "GOOD" : "LOW"
            ));
        }
        rows.sort(Comparator.comparing(ReportRowDto::primaryCode));

        long totalAll = totalPresent + totalAbsent;
        double avgPct = totalAll == 0 ? 0.0 : Math.round((totalPresent * 10000.0 / totalAll)) / 100.0;
        return new ReportSummaryDto(
                "SMART ATTEND - " + reportType.toUpperCase() + " ATTENDANCE REPORT",
                reportType.toUpperCase(),
                totalAll, totalPresent, totalAbsent, avgPct, rows
        );
    }

    @Transactional(readOnly = true)
    public byte[] exportPdf(String reportType, LocalDate date, Integer year, Integer month,
                            Long departmentId, Long subjectId, UserPrincipal actor) {
        ReportSummaryDto report = generateReport(reportType, date, year, month, departmentId, subjectId, actor);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 24, 24, 28, 28);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = new Font(Font.HELVETICA, 16, Font.BOLD, new Color(15, 23, 42));
            Font subFont = new Font(Font.HELVETICA, 10, Font.NORMAL, new Color(71, 85, 105));
            Font headFont = new Font(Font.HELVETICA, 9, Font.BOLD, Color.WHITE);
            Font cellFont = new Font(Font.HELVETICA, 9, Font.NORMAL, new Color(15, 23, 42));

            Paragraph title = new Paragraph("Kishkinda University, Ballari — SMART ATTEND", titleFont);
            doc.add(title);
            doc.add(new Paragraph(report.reportTitle() + "  |  Generated: " + LocalDate.now()
                    + "  |  Overall: " + report.averagePercentage() + "%", subFont));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(7);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{1.4f, 2.2f, 2.0f, 0.9f, 0.9f, 0.9f, 1.1f});

            String[] headers = {"Code / Date", "Name / Subject", "Context", "Present", "Absent", "Total", "Attendance %"};
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headFont));
                cell.setBackgroundColor(new Color(29, 78, 216));
                cell.setPadding(6);
                table.addCell(cell);
            }

            for (ReportRowDto r : report.rows()) {
                table.addCell(new Phrase(r.primaryCode(), cellFont));
                table.addCell(new Phrase(r.primaryName(), cellFont));
                table.addCell(new Phrase(r.secondaryInfo(), cellFont));
                table.addCell(new Phrase(String.valueOf(r.present()), cellFont));
                table.addCell(new Phrase(String.valueOf(r.absent()), cellFont));
                table.addCell(new Phrase(String.valueOf(r.total()), cellFont));
                table.addCell(new Phrase(r.percentage() + "% (" + r.status() + ")", cellFont));
            }

            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate PDF report: " + ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public byte[] exportExcel(String reportType, LocalDate date, Integer year, Integer month,
                              Long departmentId, Long subjectId, UserPrincipal actor) {
        ReportSummaryDto report = generateReport(reportType, date, year, month, departmentId, subjectId, actor);
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Attendance Report");
            Row meta = sheet.createRow(0);
            meta.createCell(0).setCellValue("Kishkinda University, Ballari - " + report.reportTitle());
            Row header = sheet.createRow(2);
            String[] cols = {"Code / Date", "Name / Subject", "Context", "Present", "Absent", "Total", "Percentage (%)", "Status"};
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);

            int rIdx = 3;
            for (ReportRowDto r : report.rows()) {
                Row row = sheet.createRow(rIdx++);
                row.createCell(0).setCellValue(r.primaryCode());
                row.createCell(1).setCellValue(r.primaryName());
                row.createCell(2).setCellValue(r.secondaryInfo());
                row.createCell(3).setCellValue(r.present());
                row.createCell(4).setCellValue(r.absent());
                row.createCell(5).setCellValue(r.total());
                row.createCell(6).setCellValue(r.percentage());
                row.createCell(7).setCellValue(r.status());
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate Excel report");
        }
    }

    private List<Attendance> loadScopedAttendance(UserPrincipal actor, LocalDate date, Integer year, Integer month,
                                                  Long departmentId, Long subjectId, String reportType) {
        LocalDate start = null;
        LocalDate end = null;
        if ("DAILY".equalsIgnoreCase(reportType)) {
            LocalDate d = date != null ? date : LocalDate.now();
            start = d;
            end = d;
        } else if ("WEEKLY".equalsIgnoreCase(reportType)) {
            LocalDate d = date != null ? date : LocalDate.now();
            start = d.minusDays(6);
            end = d;
        } else if ("MONTHLY".equalsIgnoreCase(reportType)) {
            LocalDate now = LocalDate.now();
            int y = year != null ? year : now.getYear();
            int m = month != null ? month : now.getMonthValue();
            start = LocalDate.of(y, m, 1);
            end = start.withDayOfMonth(start.lengthOfMonth());
        } else if (date != null) {
            start = date;
            end = date;
        }

        Long facultyFilter = null;
        Long studentFilter = null;
        if (actor.getRole() == Role.FACULTY) {
            Faculty f = facultyRepository.findByUserId(actor.getId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Faculty not found"));
            facultyFilter = f.getId();
        } else if (actor.getRole() == Role.STUDENT) {
            Student s = studentRepository.findByUserId(actor.getId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Student not found"));
            studentFilter = s.getId();
        }
        return attendanceRepository.findFiltered(departmentId, null, null, subjectId, facultyFilter, studentFilter, start, end);
    }
}
