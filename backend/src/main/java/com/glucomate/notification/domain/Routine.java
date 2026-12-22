package com.glucomate.notification.domain;

import java.time.LocalTime;
import java.util.Set;

/** 생활 시간 (프로필). 알림 예정 시각의 기준 */
public record Routine(LocalTime wake, LocalTime fasting, LocalTime breakfast, LocalTime lunch, LocalTime dinner,
		LocalTime bed, Set<String> alarmMeals) {

	public Routine {
		alarmMeals = Set.copyOf(alarmMeals);
	}

	/** 끼니 시각 (BREAKFAST · LUNCH · DINNER) */
	public LocalTime meal(String mealType) {
		return switch (mealType) {
			case "BREAKFAST" -> breakfast;
			case "LUNCH" -> lunch;
			case "DINNER" -> dinner;
			default -> throw new IllegalArgumentException("unknown meal type");
		};
	}

}
