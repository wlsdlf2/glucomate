package com.glucomate.user.profile;

import java.time.LocalTime;
import java.util.List;

/** 생활 시간 변경. null인 항목은 바꾸지 않는다 */
public record RoutineChange(LocalTime wake, LocalTime fasting, LocalTime breakfast, LocalTime lunch, LocalTime dinner,
		LocalTime bed, List<String> alarmMeals, String measureFrequency) {

	public static final RoutineChange NONE = new RoutineChange(null, null, null, null, null, null, null, null);

	private static final java.util.Set<String> MEALS = java.util.Set.of("BREAKFAST", "LUNCH", "DINNER");

	/** 틀린 항목 이름 (값은 담지 않음) */
	public List<String> violations() {
		var fields = new java.util.ArrayList<String>();
		if (alarmMeals != null && (alarmMeals.stream().anyMatch(java.util.Objects::isNull)
				|| !MEALS.containsAll(alarmMeals) || alarmMeals.stream().distinct().count() != alarmMeals.size())) {
			fields.add("alarmMeals");
		}
		if (measureFrequency != null && java.util.Arrays.stream(com.glucomate.user.MeasureFrequency.values())
			.noneMatch(f -> f.name().equals(measureFrequency))) {
			fields.add("measureFrequency");
		}
		return fields;
	}

	public RoutineSettings applyTo(RoutineSettings current) {
		return new RoutineSettings(or(wake, current.wake()), or(fasting, current.fasting()),
				or(breakfast, current.breakfast()), or(lunch, current.lunch()), or(dinner, current.dinner()),
				or(bed, current.bed()), or(alarmMeals, current.alarmMeals()),
				or(measureFrequency, current.measureFrequency()));
	}

	private static <T> T or(T value, T fallback) {
		return value == null ? fallback : value;
	}

}
