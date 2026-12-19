package com.glucomate.medication;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.medication.store.MedicationScheduleRepository;

/** 다른 모듈이 읽는 복약 정보 (reward의 하루 복약 몫, notification의 복약 알림) */
@Service
@Transactional(readOnly = true)
public class MedicationReadService {

	private final MedicationScheduleRepository schedules;

	MedicationReadService(MedicationScheduleRepository schedules) {
		this.schedules = schedules;
	}

	/** 그날 해당하는 활성 일정 수 */
	public int dueCountOn(long userId, LocalDate date) {
		return (int) schedules.findByUserIdAndActiveTrueOrderById(userId)
			.stream()
			.filter(s -> s.spec().dueOn(date))
			.count();
	}

}
