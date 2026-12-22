package com.glucomate.medication;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.medication.store.MedicationLog;
import com.glucomate.medication.store.MedicationLogRepository;
import com.glucomate.medication.store.MedicationScheduleRepository;

/** 다른 모듈이 읽는 복약 정보 (reward의 하루 복약 몫, notification의 복약 알림 · 복귀 환영, insight의 대시보드) */
@Service
@Transactional(readOnly = true)
public class MedicationReadService {

	private final MedicationScheduleRepository schedules;

	private final MedicationLogRepository logs;

	private final Clock clock;

	MedicationReadService(MedicationScheduleRepository schedules, MedicationLogRepository logs, Clock clock) {
		this.schedules = schedules;
		this.logs = logs;
		this.clock = clock;
	}

	/** 그날 해당하는 활성 시점과 체크 여부 (알림용, 별칭은 담지 않음) */
	public List<DueMedication> dueOn(long userId, LocalDate date) {
		var checked = logs.findByUserIdAndScheduledDate(userId, date)
			.stream()
			.map(MedicationLog::getScheduleId)
			.collect(Collectors.toSet());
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

	/**
	 * from ~ to 날짜(둘 다 포함)에 먹기로 한 몫과 먹었다고 체크한 수. 몫은 그날이 끝날 때 있던 일정(그 뒤 지운 일정도, 그날 체크했으면 셈)이고,
	 * 오늘(to가 오늘일 때) 아직 체크하지 않은 것은 때가 안 됐을 수 있어 빼고 센다.
	 */
	public Adherence adherence(long userId, LocalDate from, LocalDate to, ZoneId zone) {
		var statuses = logs.findByUserIdAndScheduledDateBetween(userId, from, to)
			.stream()
			.collect(Collectors.toMap(log -> new Share(log.getScheduleId(), log.getScheduledDate()),
					MedicationLog::getStatus));
		var today = LocalDate.now(clock.withZone(zone));
		int due = 0;
		int taken = 0;
		for (var schedule : schedules.findByUserIdOrderById(userId)) {
			var spec = schedule.spec();
			for (var date = from; !date.isAfter(to); date = date.plusDays(1)) {
				var status = statuses.get(new Share(schedule.getId(), date));
				boolean counted = status != null
						|| date.isBefore(today) && schedule.presentAtEndOf(date.plusDays(1).atStartOfDay(zone).toInstant());
				if (counted && spec.dueOn(date)) {
					due++;
					taken += "TAKEN".equals(status) ? 1 : 0;
				}
			}
		}
		return new Adherence(taken, due);
	}

	private record Share(long scheduleId, LocalDate date) {
	}

	public record Adherence(int taken, int due) {
	}

	/** 마지막으로 복약을 체크한 시각 */
	public Optional<Instant> lastCheckedAt(long userId) {
		return Optional.ofNullable(logs.findLastCheckedAt(userId));
	}

	/** 그날 해당하는 활성 일정 수 */
	public int dueCountOn(long userId, LocalDate date) {
		return (int) schedules.findByUserIdAndActiveTrueOrderById(userId)
			.stream()
			.filter(s -> s.spec().dueOn(date))
			.count();
	}

}
