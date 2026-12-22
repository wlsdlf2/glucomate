package com.glucomate.user.profile;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.glucomate.user.MeasureFrequency;

/**
 * 생활 시간 · 기본 정보 변경. null인 항목은 바꾸지 않는다.
 *
 * @param skippedMeals 안 먹는 끼니 (그 끼니 시각을 비움). 다시 시각을 보내면 먹는 끼니
 */
public record RoutineChange(LocalTime wake, LocalTime fasting, LocalTime breakfast, LocalTime lunch, LocalTime dinner,
		LocalTime bed, List<String> alarmMeals, String measureFrequency, String diabetesType, String primaryMeasure,
		Boolean usesMedication, List<String> skippedMeals) {

	public static final RoutineChange NONE = new RoutineChange(null, null, null, null, null, null, null, null, null,
			null, null, null);

	private static final Set<String> MEALS = Set.of("BREAKFAST", "LUNCH", "DINNER");

	private static final Set<String> DIABETES_TYPES = Set.of("TYPE1", "TYPE2", "PRE", "OTHER", "NONE");

	private static final Set<String> PRIMARY_MEASURES = Set.of("FASTING", "POST_MEAL");

	/** 틀린 항목 이름 (값은 담지 않음) */
	public List<String> violations() {
		var fields = new ArrayList<String>();
		if (!mealsValid(alarmMeals)) {
			fields.add("alarmMeals");
		}
		if (measureFrequency != null
				&& Arrays.stream(MeasureFrequency.values()).noneMatch(f -> f.name().equals(measureFrequency))) {
			fields.add("measureFrequency");
		}
		if (diabetesType != null && !DIABETES_TYPES.contains(diabetesType)) {
			fields.add("diabetesType");
		}
		if (primaryMeasure != null && !PRIMARY_MEASURES.contains(primaryMeasure)) {
			fields.add("primaryMeasure");
		}
		if (!mealsValid(skippedMeals) || skipsMealWithTime()) {
			fields.add("skippedMeals");
		}
		return fields;
	}

	/** 같은 요청에서 시각도 보내면서 안 먹는다고 한 끼니가 있는지 */
	private boolean skipsMealWithTime() {
		return skippedMeals != null && (breakfast != null && skippedMeals.contains("BREAKFAST")
				|| lunch != null && skippedMeals.contains("LUNCH") || dinner != null && skippedMeals.contains("DINNER"));
	}

	private static boolean mealsValid(List<String> meals) {
		return meals == null || (meals.stream().noneMatch(Objects::isNull) && MEALS.containsAll(meals)
				&& meals.stream().distinct().count() == meals.size());
	}

	public RoutineSettings applyTo(RoutineSettings current) {
		var skipped = skippedMeals == null ? List.<String>of() : skippedMeals;
		return new RoutineSettings(or(wake, current.wake()), or(fasting, current.fasting()),
				meal("BREAKFAST", skipped, breakfast, current.breakfast()),
				meal("LUNCH", skipped, lunch, current.lunch()), meal("DINNER", skipped, dinner, current.dinner()),
				or(bed, current.bed()), or(alarmMeals, current.alarmMeals()),
				or(measureFrequency, current.measureFrequency()), or(diabetesType, current.diabetesType()),
				or(primaryMeasure, current.primaryMeasure()), or(usesMedication, current.usesMedication()));
	}

	/** 안 먹는 끼니면 비우고, 아니면 보낸 시각(없으면 그대로) */
	private static LocalTime meal(String meal, List<String> skipped, LocalTime value, LocalTime current) {
		return skipped.contains(meal) ? null : or(value, current);
	}

	private static <T> T or(T value, T fallback) {
		return value == null ? fallback : value;
	}

}
