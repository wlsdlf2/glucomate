package com.glucomate.medication.store;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface MedicationScheduleRepository extends JpaRepository<MedicationSchedule, Long> {

	List<MedicationSchedule> findByUserIdAndActiveTrueOrderById(long userId);

	List<MedicationSchedule> findByUserIdOrderById(long userId);

	Optional<MedicationSchedule> findByIdAndUserIdAndActiveTrue(long id, long userId);

	/** 같은 일정의 체크를 줄 세운다 (처음 체크 판정 · upsert) */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from MedicationSchedule s where s.id = :id and s.userId = :userId and s.active = true")
	Optional<MedicationSchedule> findActiveForUpdate(long id, long userId);

}
