package com.glucomate.medication.store;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MedicationLogRepository extends JpaRepository<MedicationLog, Long> {

	List<MedicationLog> findByUserIdAndScheduledDate(long userId, LocalDate date);

	List<MedicationLog> findByUserIdAndScheduledDateBetween(long userId, LocalDate from, LocalDate to);

	@Query("select max(l.checkedAt) from MedicationLog l where l.userId = :userId")
	Instant findLastCheckedAt(long userId);

	Optional<MedicationLog> findByScheduleIdAndScheduledDate(long scheduleId, LocalDate date);

}
