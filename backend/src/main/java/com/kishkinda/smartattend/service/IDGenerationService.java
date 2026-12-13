package com.kishkinda.smartattend.service;

import com.kishkinda.smartattend.entity.IdSequence;
import com.kishkinda.smartattend.exception.AppException;
import com.kishkinda.smartattend.repository.IdSequenceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IDGenerationService {
    private final IdSequenceRepository sequenceRepository;

    public IDGenerationService(IdSequenceRepository sequenceRepository) {
        this.sequenceRepository = sequenceRepository;
    }

    @Transactional
    public String generateStudentId(int admissionYear, String departmentCode) {
        String yy = String.format("%02d", Math.floorMod(admissionYear, 100));
        String dept = normalizeDepartmentLetters(departmentCode);
        String key = "STU_" + yy + "_" + dept;
        long seq = nextSequenceValue(key);
        return String.format("KUB%s%s%03d", yy, dept, seq);
    }

    @Transactional
    public String generateFacultyId() {
        long seq = nextSequenceValue("FACULTY");
        return String.format("KUB%03d", seq);
    }

    @Transactional
    public void syncSequenceFloor(String key, long floor) {
        IdSequence seq = sequenceRepository.findByKeyForUpdate(key)
                .orElseGet(() -> sequenceRepository.save(new IdSequence(key, floor)));
        if (seq.getNextVal() < floor) {
            seq.setNextVal(floor);
            sequenceRepository.save(seq);
        }
    }

    private String normalizeDepartmentLetters(String rawCode) {
        String clean = rawCode == null ? "" : rawCode.trim().toUpperCase().replaceAll("[^A-Z]", "");
        if (clean.length() < 2) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Department code must contain at least 2 letters (e.g., CSE, ECE, EEE, AIML).");
        }
        return clean;
    }

    private long nextSequenceValue(String key) {
        IdSequence seq = sequenceRepository.findByKeyForUpdate(key).orElse(null);
        if (seq == null) {
            seq = new IdSequence(key, 2L);
            sequenceRepository.saveAndFlush(seq);
            return 1L;
        }
        long current = seq.getNextVal();
        seq.setNextVal(current + 1L);
        sequenceRepository.save(seq);
        return current;
    }
}
