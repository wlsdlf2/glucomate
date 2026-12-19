package com.glucomate.notification.domain;

import java.time.LocalTime;
import java.util.Set;

/** 생활 시간 (프로필). 알림 예정 시각의 기준. 끼니 시각 null = 안 먹음 */
public record Routine(LocalTime wake, LocalTime fasting, LocalTime breakfast, LocalTime lunch, LocalTime dinner,
		LocalTime bed, Set<String> alarmMeals) {

	public Routine {
		alarmMeals = Set.copyOf(alarmMeals);
	}

	/** 안 먹는 끼니 앞뒤 복약에 쓰는 기본 끼니 시각 (프로필 기본값 V19와 같음) */
	private static final java.util.Map<String, LocalTime> DEFAULT_MEALS = java.util.Map.of("BREAKFAST",
			LocalTime.of(8, 0), "LUNCH", LocalTime.of(12, 30), "DINNER", LocalTime.of(19, 0));

	public boolean eats(String mealType) {
		return meal(mealType) != null;
	}

	/** 끼니 시각, 안 먹는 끼니면 기본 끼니 시각 */
	public LocalTime mealOrDefault(String mealType) {
		var time = meal(mealType);
		return time != null ? time : DEFAULT_MEALS.get(mealType);
	}

	/** 끼니 시각 (BREAKFAST · LUNCH · DINNER), 안 먹으면 null */
	public LocalTime meal(String mealType) {
		return switch (mealType) {
			case "BREAKFAST" -> breakfast;
			case "LUNCH" -> lunch;
			case "DINNER" -> dinner;
			default -> throw new IllegalArgumentException("unknown meal type");
		};
	}

}
