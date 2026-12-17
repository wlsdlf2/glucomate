package com.glucomate.record.meal;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MealRecordRepository extends JpaRepository<MealRecord, Long> {

	Optional<MealRecord> findByUserIdAndClientRequestId(Long userId, UUID clientRequestId);

}
