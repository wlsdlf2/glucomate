package com.glucomate.notification.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 지금 보낼 알림을 고른다 (docs/phase4-issues.md 41 · 42번, 기능 명세 F-07 · F-09) */
public class AlarmPlanner {

	/** 방해 금지 시간에 보내지 않는 유형 (공복 · 식후 · 복약은 사용자가 정한 시각이라 보냄) */
	private static final Set<AlarmType> QUIET = Set.of(AlarmType.MEAL_CHECK, AlarmType.MISSION, AlarmType.REENGAGE);

	/** 측정 빈도 맞춤: 끼니 확인 · 식후 알림을 모든 끼니에 */
	private static final Set<String> EVERY_MEAL = Set.of("DAILY_3_PLUS", "CGM");

	private static final List<String> MEALS = List.of("BREAKFAST", "LUNCH", "DINNER");

	private final AlarmSettings settings;

	private final RecordGap gap;

	private final FrequencyRules frequencyRules;

	public AlarmPlanner(AlarmSettings settings, RecordGap gap, FrequencyRules frequencyRules) {
		this.settings = settings;
		this.gap = gap;
		this.frequencyRules = frequencyRules;
	}

	public AlarmPlan plan(AlarmFacts facts, Instant now) {
		var candidates = new ArrayList<Alarm>();
		var routine = facts.routine();
		var today = facts.today().toString();
		var stage = gap.stageOf(facts.daysSinceRecord());
		boolean everyMeal = EVERY_MEAL.contains(facts.measureFrequency());
		boolean fewDays = "LESS_THAN_DAILY".equals(facts.measureFrequency());
		boolean measureDay = !fewDays || settings.fewMeasureDays().contains(facts.today().getDayOfWeek());
		var meals = everyMeal ? MEALS.stream().filter(routine::eats).toList() : representative(routine).stream().toList();
		// 하루 1회 미만이면 주로 재는 쪽만 (고르지 않았으면 둘 다)
		boolean fastingOn = measureDay && !(fewDays && "POST_MEAL".equals(facts.primaryMeasure()));
		boolean postMealOn = measureDay && !(fewDays && "FASTING".equals(facts.primaryMeasure()));
		if (!facts.fastingRecorded() && fastingOn) {
			candidates.add(alarm(AlarmType.FASTING, "FASTING:" + today, at(facts, routine.fasting()), null, null, null,
					null));
		}
		for (var meal : meals) {
			if (!facts.mealsEaten().containsKey(meal)) {
				candidates.add(alarm(AlarmType.MEAL_CHECK, "MEAL_CHECK:" + meal + ":" + today,
						at(facts, routine.meal(meal)).plus(Duration.ofMinutes(settings.mealCheckDelayMinutes())), meal,
						null, null, null));
			}
		}
		for (var post : facts.postMeals()) {
			if (postMealOn && (everyMeal || meals.contains(post.mealType()))) {
				candidates.add(alarm(AlarmType.POST_MEAL, "POST_MEAL:" + post.mealRecordId(), post.alarmAt(),
						post.mealType(), post.mealRecordId(), null, null));
			}
		}
		for (var mission : facts.missions()) {
			if (!mission.performedToday() && MEALS.contains(mission.mealType()) && routine.eats(mission.mealType())) {
				candidates.add(alarm(AlarmType.MISSION, "MISSION:" + mission.missionId() + ":" + today,
						at(facts, routine.meal(mission.mealType())).minus(Duration.ofMinutes(settings.missionBeforeMealMinutes())),
						mission.mealType(),
						null, null, null));
			}
		}
		if (stage != RecordGap.Stage.NORMAL) {
			// 기록이 끊기면 평소 알림 대신 다시 시작 알림 하나 (복약은 사용자가 정한 일정이라 그대로)
			candidates.clear();
			if (gap.nudgesOn(facts.daysSinceRecord())) {
				candidates.add(new Alarm(AlarmType.REENGAGE, "REENGAGE:" + today, at(facts, mealOrDefault(routine, "DINNER")), null,
						null, null, null, null, stage));
			}
		}
		addMedications(facts, facts.today(), facts.medications(), candidates);
		// 자정 직전 · 자정을 넘는 취침 시각은 다음 날 회차에서 어제 몫으로
		addMedications(facts, facts.today().minusDays(1), facts.medicationsYesterday(), candidates);
		var window = Duration.ofMinutes(settings.sendWindowMinutes());
		var due = candidates.stream()
			.filter(a -> enabled(facts, a.type()))
			.filter(a -> !facts.sentKeys().contains(a.key()))
			.filter(a -> !a.dueAt().isAfter(now) && a.dueAt().isAfter(now.minus(window)))
			.filter(a -> !QUIET.contains(a.type()) || !settings.quiet(a.dueAt().atZone(facts.zone()).toLocalTime()))
			.filter(a -> frequencyAllows(facts, a))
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

	/** 하루 3회 미만일 때 알림을 보낼 끼니: 고른 끼니 중 가장 늦은 끼니 */
	private static Optional<String> representative(Routine routine) {
		return MEALS.reversed().stream().filter(routine.alarmMeals()::contains).filter(routine::eats).findFirst();
	}

	/** 다시 시작 알림은 따로 끄는 항목이 없어, 복약 말고 켜 둔 알림이 하나라도 있을 때만 */
	private static boolean enabled(AlarmFacts facts, AlarmType type) {
		if (type == AlarmType.REENGAGE) {
			return facts.enabled().stream().anyMatch(t -> t != AlarmType.MEDICATION);
		}
		return facts.enabled().contains(type);
	}

	private boolean frequencyAllows(AlarmFacts facts, Alarm alarm) {
		var key = FrequencyLevel.keyOf(alarm.type(), alarm.mealType());
		var frequency = key == null ? null : facts.frequencies().get(key);
		return frequency == null || frequencyRules.sendsOn(frequency.level(), frequency.adjustedOn(), facts.today());
	}

	private void addMedications(AlarmFacts facts, LocalDate date, List<AlarmFacts.MedicationDue> meds,
			List<Alarm> candidates) {
		for (var med : meds) {
			if (!med.checked()) {
				candidates.add(new Alarm(AlarmType.MEDICATION, "MEDICATION:" + med.scheduleId() + ":" + date,
						medicationTime(facts, date, med), null, null, med.scheduleId(), med.slot(), slotLabel(med), null));
			}
		}
	}

	private static String slotLabel(AlarmFacts.MedicationDue med) {
		if ("CUSTOM".equals(med.slot()) && med.customTime() != null) {
			return med.customTime().toString();
		}
		return med.slotLabel();
	}

	private Instant medicationTime(AlarmFacts facts, LocalDate date, AlarmFacts.MedicationDue med) {
		var routine = facts.routine();
		var before = Duration.ofMinutes(settings.medicationBeforeMealMinutes());
		var after = Duration.ofMinutes(settings.medicationAfterMealMinutes());
		return switch (med.slot()) {
			case "WAKE_UP" -> at(facts, date, routine.wake());
			case "BEFORE_BREAKFAST" -> at(facts, date, mealOrDefault(routine, "BREAKFAST")).minus(before);
			case "AFTER_BREAKFAST" -> afterMeal(facts, date, "BREAKFAST").plus(after);
			case "AFTER_LUNCH" -> afterMeal(facts, date, "LUNCH").plus(after);
			case "BEFORE_DINNER" -> at(facts, date, mealOrDefault(routine, "DINNER")).minus(before);
			case "AFTER_DINNER" -> afterMeal(facts, date, "DINNER").plus(after);
			// 기상 시각보다 이른 취침 시각은 자정을 넘긴 그날 밤
			case "BEDTIME" -> at(facts, date, routine.bed())
				.plus(Duration.ofDays(routine.bed().isBefore(routine.wake()) ? 1 : 0));
			default -> at(facts, date, med.customTime());
		};
	}

	/** 그날 그 끼니를 적었으면 먹은 시각, 아니면 평소 끼니 시각 (어제 몫은 평소 끼니 시각) */
	private Instant afterMeal(AlarmFacts facts, LocalDate date, String meal) {
		var eaten = date.equals(facts.today()) ? facts.mealsEaten().get(meal) : null;
		return eaten != null ? eaten : at(facts, date, mealOrDefault(facts.routine(), meal));
	}

	/** 끼니 시각, 안 먹는 끼니면 기본 끼니 시각 */
	private LocalTime mealOrDefault(Routine routine, String meal) {
		var time = routine.meal(meal);
		return time != null ? time : settings.defaultMealTimes().get(meal);
	}

	private static Instant at(AlarmFacts facts, LocalDate date, LocalTime time) {
		return date.atTime(time).atZone(facts.zone()).toInstant();
	}

	private static Instant at(AlarmFacts facts, LocalTime time) {
		return at(facts, facts.today(), time);
	}

	private static Alarm alarm(AlarmType type, String key, Instant dueAt, String mealType, Long mealRecordId,
			Long scheduleId, String slot) {
		return new Alarm(type, key, dueAt, mealType, mealRecordId, scheduleId, slot, null, null);
	}

}
