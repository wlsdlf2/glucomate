package com.glucomate.mission.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.glucomate.mission.domain.MissionRecords.Meal;

/**
 * 실험 기간의 하루 수행 · 상태 (docs/phase4-issues.md 33번). 수행은 시작 시각 이후 · 마지막 날까지의 기록만 본다.
 */
public class MissionJudge {

	private final MissionSettings settings;

	public MissionJudge(MissionSettings settings) {
		this.settings = settings;
	}

	public MissionProgress progress(ActiveMission mission, MissionRecords records, ZoneId zone) {
		var target = mission.target();
		return switch (target.template()) {
			case M01 -> byMeals(records, zone, linked(mission, records, zone).stream()
				.filter(m -> target.coversMeal(m.type()))
				.filter(m -> carbsLowered(m.carbs(), mission.usualCarbs()))
				.toList());
			case M02 -> byMeals(records, zone, mealsInPeriod(mission, records, zone).stream()
				.filter(m -> target.coversMeal(m.type()))
				.filter(m -> walkedAfter(m, records))
				.toList());
			case M03 -> byMeals(records, zone, linked(mission, records, zone).stream()
				.filter(m -> m.menuId() == null || !m.menuId().equals(target.menuId()))
				.toList());
			case M04 -> {
				Set<Long> paired = records.pairs().stream().map(MissionRecords.Pair::mealId).collect(Collectors.toSet());
				yield byMeals(records, zone, mealsInPeriod(mission, records, zone).stream()
					.filter(m -> target.coversMeal(m.type()))
					.filter(m -> paired.contains(m.id()))
					.toList());
			}
			case M05 -> new MissionProgress(firstPerDay(records.readings()
				.stream()
				.filter(r -> inPeriod(mission, r.measuredAt(), zone))
				.filter(r -> target.slot() != null && target.slot().contains(r.measuredAt().atZone(zone).getHour()))
				.map(r -> new PerformedDay(r.measuredAt().atZone(zone).toLocalDate(), "GLUCOSE", r.id(), r.measuredAt()))
				.toList()), List.of());
			case M06 -> new MissionProgress(firstPerDay(records.fastingDays()
				.stream()
				.filter(f -> inPeriod(mission, f.measuredAt(), zone))
				.map(f -> new PerformedDay(f.date(), "GLUCOSE", f.recordId(), f.measuredAt()))
				.toList()), List.of());
			case M07 -> byMeals(records, zone, linked(mission, records, zone).stream()
				.filter(m -> m.type() == MealKind.DINNER)
				.filter(m -> MissionTarget.DINNER_TIME.equals(target.key())
						? m.eatenAt().atZone(zone).getHour() < settings.earlyDinnerCutoffHour()
						: m.carbs() != CarbsLevel.HIGH)
				.toList());
		};
	}

	/** 수행한 날이 목표 횟수에 닿으면 끝남, 기간이 끝났는데 못 닿으면 못 채움 */
	public MissionStatus statusAfter(ActiveMission mission, int performedDays, java.time.LocalDate today) {
		if (performedDays >= mission.targetCount()) {
			return MissionStatus.COMPLETED;
		}
		return mission.period().isOver(today) ? MissionStatus.FAILED : MissionStatus.IN_PROGRESS;
	}

	/** 시작 전 기준선 기간 대상 끼니에서 가장 많이 적은 탄수 정도, 같으면 높은 쪽. 적은 식사가 없으면 null */
	public CarbsLevel usualCarbs(MissionTarget target, MissionRecords records, Instant startsAt) {
		var from = startsAt.minus(Duration.ofDays(settings.baselineWindowDays()));
		Map<CarbsLevel, Integer> counts = new EnumMap<>(CarbsLevel.class);
		for (var meal : records.meals()) {
			boolean inWindow = !meal.eatenAt().isBefore(from) && meal.eatenAt().isBefore(startsAt);
			if (inWindow && meal.carbs() != null && target.coversMeal(meal.type())) {
				counts.merge(meal.carbs(), 1, Integer::sum);
			}
		}
		return counts.entrySet()
			.stream()
			.max(Map.Entry.<CarbsLevel, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
			.map(Map.Entry::getKey)
			.orElse(null);
	}

	/** 평소보다 낮거나, '적게'이거나, 적지 않았음(넣은 것을 믿음). 평소를 모르면 넣은 식사는 모두 */
	private static boolean carbsLowered(CarbsLevel carbs, CarbsLevel usual) {
		return carbs == null || usual == null || carbs == CarbsLevel.LOW || carbs.compareTo(usual) < 0;
	}

	private boolean walkedAfter(Meal meal, MissionRecords records) {
		var until = meal.eatenAt().plus(Duration.ofMinutes(settings.walkAfterMealMinutes()));
		return records.exercises()
			.stream()
			.anyMatch(e -> !e.startedAt().isBefore(meal.eatenAt()) && !e.startedAt().isAfter(until));
	}

	private static List<Meal> linked(ActiveMission mission, MissionRecords records, ZoneId zone) {
		return mealsInPeriod(mission, records, zone).stream()
			.filter(m -> Objects.equals(m.missionId(), mission.id()))
			.toList();
	}

	private static List<Meal> mealsInPeriod(ActiveMission mission, MissionRecords records, ZoneId zone) {
		return records.meals().stream().filter(m -> inPeriod(mission, m.eatenAt(), zone)).toList();
	}

	private static boolean inPeriod(ActiveMission mission, Instant at, ZoneId zone) {
		return !at.isBefore(mission.startsAt()) && mission.period().contains(at.atZone(zone).toLocalDate());
	}

	private static MissionProgress byMeals(MissionRecords records, ZoneId zone, List<Meal> performed) {
		var sorted = performed.stream().sorted(Comparator.comparing(Meal::eatenAt).thenComparing(Meal::id)).toList();
		var days = firstPerDay(sorted.stream()
			.map(m -> new PerformedDay(m.eatenAt().atZone(zone).toLocalDate(), "MEAL", m.id(), m.eatenAt()))
			.toList());
		return new MissionProgress(days, sorted.stream().map(Meal::id).toList());
	}

	private static List<PerformedDay> firstPerDay(List<PerformedDay> days) {
		var first = new TreeMap<java.time.LocalDate, PerformedDay>();
		for (var day : days) {
			first.merge(day.date(), day, (a, b) -> b.performedAt().isBefore(a.performedAt()) ? b : a);
		}
		return new ArrayList<>(first.values());
	}

}
