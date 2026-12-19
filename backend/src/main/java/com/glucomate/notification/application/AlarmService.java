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
import com.glucomate.notification.domain.AlarmCopy;
import com.glucomate.notification.domain.AlarmFacts;
import com.glucomate.notification.domain.AlarmPlanner;
import com.glucomate.notification.domain.AlarmSettings;
import com.glucomate.notification.domain.AlarmType;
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
		var plan = planner.plan(facts(userId, now), now);
		for (var alarm : plan.send()) {
			String slotLabel = alarm.slot() == null ? null : slotLabel(userId, alarm.scheduleId(), now);
			dispatcher.send(userId, AlarmCopy.message(alarm, slotLabel), alarm.dueAt());
		}
		for (var alarm : plan.skipped()) {
			dispatcher.skipByCap(userId, AlarmCopy.message(alarm, null), alarm.dueAt());
		}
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
		var meds = medications.dueOn(userId, today)
			.stream()
			.map(m -> new AlarmFacts.MedicationDue(m.scheduleId(), m.slot(), m.customTime(), m.checked()))
			.toList();
		var reminders = missions.mealReminders(userId, today)
			.stream()
			.map(m -> new AlarmFacts.MissionDue(m.missionId(), m.mealType(), m.performedToday()))
			.toList();
		var on = EnumSet.noneOf(AlarmType.class);
		on.addAll(enabled.enabledTypes(userId));
		var lastActive = records.lastRecordedAt(userId).orElseGet(() -> users.joinedAt(userId));
		int daysSinceRecord = (int) java.time.temporal.ChronoUnit.DAYS.between(lastActive.atZone(zone).toLocalDate(),
				today);
		return new AlarmFacts(today, zone, routine, on, users.measureFrequencyOf(userId).name(), daysSinceRecord,
				frequency.adjust(userId, zone), fasting, eaten, post, meds, reminders,
				new HashSet<>(logs.findKeys(userId, dayStart, dayEnd)), (int) logs.countSent(userId, dayStart, dayEnd));
	}

	private String slotLabel(long userId, Long scheduleId, Instant now) {
		var today = now.atZone(users.zoneOf(userId)).toLocalDate();
		return medications.dueOn(userId, today)
			.stream()
			.filter(m -> scheduleId != null && m.scheduleId() == scheduleId)
			.findFirst()
			.map(m -> m.slot().equals("CUSTOM") && m.customTime() != null ? m.customTime().toString() : m.slotLabel())
			.orElse("오늘");
	}

}
