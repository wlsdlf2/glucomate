package com.glucomate.notification.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** 지금 보낼 알림을 고른다 (docs/phase4-issues.md 41번, 기능 명세 F-07 · F-09) */
public class AlarmPlanner {

	/** 방해 금지 시간에 보내지 않는 유형 (공복 · 식후 · 복약은 사용자가 정한 시각이라 보냄) */
	private static final Set<AlarmType> QUIET = Set.of(AlarmType.MEAL_CHECK, AlarmType.MISSION);

	private static final List<String> MEALS = List.of("BREAKFAST", "LUNCH", "DINNER");

	private final AlarmSettings settings;

	public AlarmPlanner(AlarmSettings settings) {
		this.settings = settings;
	}

	public AlarmPlan plan(AlarmFacts facts, Instant now) {
		var candidates = new ArrayList<Alarm>();
		var routine = facts.routine();
		var today = facts.today().toString();
		if (!facts.fastingRecorded()) {
			candidates.add(alarm(AlarmType.FASTING, "FASTING:" + today, at(facts, routine.fasting()), null, null, null,
					null));
		}
		for (var meal : MEALS) {
			if (routine.alarmMeals().contains(meal) && !facts.mealsEaten().containsKey(meal)) {
				candidates.add(alarm(AlarmType.MEAL_CHECK, "MEAL_CHECK:" + meal + ":" + today,
						at(facts, routine.meal(meal)).plus(Duration.ofMinutes(settings.mealCheckDelayMinutes())), meal,
						null, null, null));
			}
		}
		for (var post : facts.postMeals()) {
			candidates.add(alarm(AlarmType.POST_MEAL, "POST_MEAL:" + post.mealRecordId(), post.alarmAt(),
					post.mealType(), post.mealRecordId(), null, null));
		}
		for (var med : facts.medications()) {
			if (!med.checked()) {
				candidates.add(alarm(AlarmType.MEDICATION, "MEDICATION:" + med.scheduleId() + ":" + today,
						medicationTime(facts, med), null, null, med.scheduleId(), med.slot()));
			}
		}
		for (var mission : facts.missions()) {
			if (!mission.performedToday()) {
				candidates.add(alarm(AlarmType.MISSION, "MISSION:" + mission.missionId() + ":" + today,
						at(facts, routine.meal(mission.mealType())).minus(Duration.ofMinutes(30)), mission.mealType(),
						null, null, null));
			}
		}
		var window = Duration.ofMinutes(settings.sendWindowMinutes());
		var due = candidates.stream()
			.filter(a -> facts.enabled().contains(a.type()))
			.filter(a -> !facts.sentKeys().contains(a.key()))
			.filter(a -> !a.dueAt().isAfter(now) && a.dueAt().isAfter(now.minus(window)))
			.filter(a -> !QUIET.contains(a.type()) || !settings.quiet(a.dueAt().atZone(facts.zone()).toLocalTime()))
			.sorted(Comparator.comparingInt(Alarm::priority).thenComparing(Alarm::dueAt))
			.toList();
		var send = new ArrayList<Alarm>();
		var skipped = new ArrayList<Alarm>();
		int room = settings.dailyCap() - facts.sentCount();
		for (var alarm : due) {
			if (alarm.type() == AlarmType.MEDICATION) {
				send.add(alarm);
			}
			else if (room > 0) {
				send.add(alarm);
				room--;
			}
			else {
				skipped.add(alarm);
			}
		}
		return new AlarmPlan(send, skipped);
	}

	private Instant medicationTime(AlarmFacts facts, AlarmFacts.MedicationDue med) {
		var routine = facts.routine();
		var before = Duration.ofMinutes(settings.medicationBeforeMealMinutes());
		var after = Duration.ofMinutes(settings.medicationAfterMealMinutes());
		return switch (med.slot()) {
			case "WAKE_UP" -> at(facts, routine.wake());
			case "BEFORE_BREAKFAST" -> at(facts, routine.breakfast()).minus(before);
			case "AFTER_BREAKFAST" -> afterMeal(facts, "BREAKFAST").plus(after);
			case "AFTER_LUNCH" -> afterMeal(facts, "LUNCH").plus(after);
			case "BEFORE_DINNER" -> at(facts, routine.dinner()).minus(before);
			case "AFTER_DINNER" -> afterMeal(facts, "DINNER").plus(after);
			case "BEDTIME" -> at(facts, routine.bed());
			default -> at(facts, med.customTime());
		};
	}

	/** 그 끼니를 적었으면 먹은 시각, 아니면 평소 끼니 시각 */
	private static Instant afterMeal(AlarmFacts facts, String meal) {
		var eaten = facts.mealsEaten().get(meal);
		return eaten != null ? eaten : at(facts, facts.routine().meal(meal));
	}

	private static Instant at(AlarmFacts facts, LocalTime time) {
		return facts.today().atTime(time).atZone(facts.zone()).toInstant();
	}

	private static Alarm alarm(AlarmType type, String key, Instant dueAt, String mealType, Long mealRecordId,
			Long scheduleId, String slot) {
		return new Alarm(type, key, dueAt, mealType, mealRecordId, scheduleId, slot);
	}

}
