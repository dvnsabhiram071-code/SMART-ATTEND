package com.kishkinda.smartattend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "id_sequences")
public class IdSequence {
    @Id
    @Column(name = "sequence_key", length = 64)
    private String sequenceKey;

    @Column(name = "next_val", nullable = false)
    private Long nextVal = 1L;

    public IdSequence() {}
    public IdSequence(String sequenceKey, Long nextVal) {
        this.sequenceKey = sequenceKey;
        this.nextVal = nextVal;
    }

    public String getSequenceKey() { return sequenceKey; }
    public void setSequenceKey(String sequenceKey) { this.sequenceKey = sequenceKey; }
    public Long getNextVal() { return nextVal; }
    public void setNextVal(Long nextVal) { this.nextVal = nextVal; }
}
