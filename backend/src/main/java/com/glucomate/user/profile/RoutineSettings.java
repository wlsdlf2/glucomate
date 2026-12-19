package com.glucomate.user.profile;

import java.time.LocalTime;
import java.util.List;

/**
 * 생활 시간 · 알림 대상 끼니 · 측정 빈도 (알림 예정 시각의 기준).
 *
 * @param fasting 평소 공복 측정 시각
 * @param alarmMeals 끼니 확인 알림 대상 끼니 (BREAKFAST · LUNCH · DINNER). 식후 알림을 끼니로 거르는 것은 측정 빈도 맞춤(42번)에서
 */
public record RoutineSettings(LocalTime wake, LocalTime fasting, LocalTime breakfast, LocalTime lunch,
		LocalTime dinner, LocalTime bed, List<String> alarmMeals, String measureFrequency) {

	public RoutineSettings {
		alarmMeals = List.copyOf(alarmMeals);
	}

}
