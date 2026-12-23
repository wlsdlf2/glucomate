package com.glucomate.notification.application;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.glucomate.medication.MedicationReadService;
import com.glucomate.mission.MissionReadService;
import com.glucomate.notification.domain.Alarm;
import com.glucomate.notification.domain.AlarmCopy;
import com.glucomate.notification.domain.AlarmFacts;
import com.glucomate.notification.domain.AlarmPlanner;
import com.glucomate.notification.domain.AlarmSettings;
import com.glucomate.notification.domain.AlarmType;
import com.glucomate.notification.domain.PushMessage;
import com.glucomate.notification.domain.Routine;
import com.glucomate.notification.postmeal.PostMealAlarms;
import com.glucomate.notification.store.DeviceTokenRepository;
import com.glucomate.notification.store.NotificationLogRepository;
import com.glucomate.record.RecordReadService;
import com.glucomate.user.UserService;

/** 알림 회차: 사용자마다 지금 보낼 알림을 골라 보낸다 (docs/phase4-issues.md 41번) */
@Service
public class AlarmService {

	private static final Logger log = LoggerFactory.getLogger(AlarmService.class);

	private final AlarmPlanner planner;

	private final AlarmSettings settings;

	private final UserService users;

	private final RecordReadService records;

	private final MedicationReadService medications;

	private final MissionReadService missions;

	private final PostMealAlarms postMeals;

	private final NotificationLogRepository logs;

	private final DeviceTokenRepository tokens;

	private final NotificationSettingsService enabled;

	private final NotificationDispatcher dispatcher;

	private final FrequencyService frequency;

	AlarmService(AlarmPlanner planner, AlarmSettings settings, UserService users, RecordReadService records,
			MedicationReadService medications, MissionReadService missions, PostMealAlarms postMeals,
			NotificationLogRepository logs, DeviceTokenRepository tokens, NotificationSettingsService enabled,
			NotificationDispatcher dispatcher, FrequencyService frequency) {
		this.planner = planner;
		this.settings = settings;
		this.users = users;
		this.records = records;
		this.medications = medications;
		this.missions = missions;
		this.postMeals = postMeals;
		this.logs = logs;
		this.tokens = tokens;
		this.enabled = enabled;
		this.dispatcher = dispatcher;
		this.frequency = frequency;
	}

	/** 기기 토큰이 있는 모든 사용자. 한 사람이 실패해도 다음 사람으로 (로그에는 사용자 id · 예외 종류만) */
	public void runAll(Instant now) {
		for (var userId : tokens.findUserIds()) {
			try {
				runFor(userId, now);
			}
			catch (RuntimeException e) {
				log.warn("알림 회차 실패 userId={} error={}", userId, e.getClass().getSimpleName());
			}
		}
	}

	public void runFor(long userId, Instant now) {
		// 건강정보 동의를 철회하면 기록할 수 없으니 기록하자는 알림도 보내지 않는다
		if (!users.isHealthConsentActive(userId)) {
			return;
		}
		var plan = planner.plan(facts(userId, now), now);
		for (var alarm : plan.send()) {
			dispatcher.send(userId, message(alarm), alarm.dueAt());
		}
		for (var alarm : plan.skipped()) {
			dispatcher.skipByCap(userId, message(alarm), alarm.dueAt());
		}
	}

	/** 끼니 확인에는 평소 끼니 시각(알림 시각 - 지연)을 담는다: 알림 버튼으로 기록할 식사 시각 */
	private PushMessage message(Alarm alarm) {
		var message = AlarmCopy.message(alarm);
		return alarm.type() == AlarmType.MEAL_CHECK
				? message.with("eatenAt", alarm.dueAt().minus(Duration.ofMinutes(settings.mealCheckDelayMinutes())))
				: message;
	}

	private AlarmFacts facts(long userId, Instant now) {
		var zone = users.zoneOf(userId);
		LocalDate today = now.atZone(zone).toLocalDate();
		var dayStart = today.atStartOfDay(zone).toInstant();
		var dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant();
		var r = users.routineOf(userId);
		var routine = new Routine(r.wake(), r.fasting(), r.breakfast(), r.lunch(), r.dinner(), r.bed(), r.alarmMeals());
		var input = records.missionInput(userId, dayStart, now.plusSeconds(1));
		Map<String, Instant> eaten = new HashMap<>();
		Map<Long, String> mealTypes = new HashMap<>();
		for (var meal : input.meals()) {
			eaten.merge(meal.mealType(), meal.eatenAt(), (a, b) -> a.isBefore(b) ? a : b);
			mealTypes.put(meal.id(), meal.mealType());
		}
		boolean fasting = input.fastingDays().stream().anyMatch(f -> f.date().equals(today));
		var window = Duration.ofMinutes(settings.sendWindowMinutes());
		var post = postMeals.due(userId, now.minus(window), now)
			.stream()
			.map(d -> new AlarmFacts.PostMealDue(d.mealRecordId(), mealTypes.get(d.mealRecordId()), d.alarmAt()))
			.toList();
		// 복약 사용 여부는 온보딩 답이 아니라 활성 일정으로 본다
		var meds = medicationsOn(userId, today);
		var medsYesterday = medicationsOn(userId, today.minusDays(1));
		var reminders = missions.mealReminders(userId, today)
			.stream()
			.map(m -> new AlarmFacts.MissionDue(m.missionId(), m.mealType(), m.performedToday()))
			.toList();
		var on = EnumSet.noneOf(AlarmType.class);
		on.addAll(enabled.enabledTypes(userId));
		var lastActive = records.lastRecordedAt(userId).orElseGet(() -> users.joinedAt(userId));
		int daysSinceRecord = (int) java.time.temporal.ChronoUnit.DAYS.between(lastActive.atZone(zone).toLocalDate(),
				today);
		return new AlarmFacts(today, zone, routine, on, users.measureFrequencyOf(userId).name(), r.primaryMeasure(),
				daysSinceRecord,
				frequency.adjust(userId, zone), fasting, eaten, post, meds, medsYesterday, reminders,
				// 어제 몫 복약 · 날짜 없는 식후 키는 자정 전에 보냈을 수 있어 어제부터 읽는다 (상한은 오늘만 센다)
				new HashSet<>(logs.findKeys(userId, dayStart.minus(Duration.ofDays(1)), dayEnd)),
				(int) logs.countSent(userId, dayStart, dayEnd));
	}

	private java.util.List<AlarmFacts.MedicationDue> medicationsOn(long userId, LocalDate date) {
		return medications.dueOn(userId, date)
			.stream()
			.map(m -> new AlarmFacts.MedicationDue(m.scheduleId(), m.slot(), m.slotLabel(), m.customTime(), m.checked()))
			.toList();
	}

}
