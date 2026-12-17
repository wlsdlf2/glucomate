package com.glucomate.record.glucose;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GlucoseRecordRepository extends JpaRepository<GlucoseRecord, Long> {

	Optional<GlucoseRecord> findByUserIdAndClientRequestId(Long userId, UUID clientRequestId);

}
