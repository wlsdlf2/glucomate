package com.glucomate.medication;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.medication.store.MedicationLog;
import com.glucomate.medication.store.MedicationLogRepository;
import com.glucomate.medication.store.MedicationScheduleRepository;

/** 다른 모듈이 읽는 복약 정보 (reward의 하루 복약 몫, notification의 복약 알림) */
@Service
@Transactional(readOnly = true)
public class MedicationReadService {

	private final MedicationScheduleRepository schedules;

	private final MedicationLogRepository logs;

	MedicationReadService(MedicationScheduleRepository schedules, MedicationLogRepository logs) {
		this.schedules = schedules;
		this.logs = logs;
	}

	/** 그날 해당하는 활성 시점과 체크 여부 (알림용, 별칭은 담지 않음) */
	public List<DueMedication> dueOn(long userId, LocalDate date) {
		var checked = logs.findByUserIdAndScheduledDate(userId, date)
			.stream()
			.map(MedicationLog::getScheduleId)
			.collect(java.util.stream.Collectors.toSet());
		return schedules.findByUserIdAndActiveTrueOrderById(userId)
			.stream()
			.filter(s -> s.spec().dueOn(date))
			.map(s -> new DueMedication(s.getId(), s.spec().slot().name(), s.spec().slot().label(),
					s.spec().customTime(), checked.contains(s.getId())))
			.toList();
	}

	/** @param slotLabel 시점 이름 (알림 문구에 약 이름 대신) */
	public record DueMedication(long scheduleId, String slot, String slotLabel, LocalTime customTime,
			boolean checked) {
	}

	/** 그날 해당하는 활성 일정 수 */
	public int dueCountOn(long userId, LocalDate date) {
		return (int) schedules.findByUserIdAndActiveTrueOrderById(userId)
			.stream()
			.filter(s -> s.spec().dueOn(date))
			.count();
	}

}
