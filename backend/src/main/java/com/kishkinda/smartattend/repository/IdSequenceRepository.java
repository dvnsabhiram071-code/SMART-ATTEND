package com.kishkinda.smartattend.repository;

import com.kishkinda.smartattend.entity.IdSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface IdSequenceRepository extends JpaRepository<IdSequence, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM IdSequence s WHERE s.sequenceKey = :key")
    Optional<IdSequence> findByKeyForUpdate(@Param("key") String key);
}
