package com.glucomate.record.exercise;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ExerciseRecordRepository extends JpaRepository<ExerciseRecord, Long> {

	Optional<ExerciseRecord> findByUserIdAndClientRequestId(Long userId, UUID clientRequestId);

}
