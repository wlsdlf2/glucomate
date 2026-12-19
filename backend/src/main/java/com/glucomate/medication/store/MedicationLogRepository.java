package com.glucomate.medication.store;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicationLogRepository extends JpaRepository<MedicationLog, Long> {

	List<MedicationLog> findByUserIdAndScheduledDate(long userId, LocalDate date);

	Optional<MedicationLog> findByScheduleIdAndScheduledDate(long scheduleId, LocalDate date);

}
