package com.glucomate.user.profile;

import java.time.LocalTime;
import java.util.List;

/**
 * 생활 시간 · 알림 대상 끼니 · 측정 빈도와 온보딩 기본 정보 (알림 예정 시각의 기준).
 *
 * @param fasting 평소 공복 측정 시각
 * @param breakfast 평소 아침 시각 (null = 안 먹음, 점심 · 저녁도 같음)
 * @param alarmMeals 끼니 확인 알림 대상 끼니 (BREAKFAST · LUNCH · DINNER). 식후 알림을 끼니로 거르는 것은 측정 빈도 맞춤(42번)에서
 * @param diabetesType TYPE1 · TYPE2 · PRE · OTHER · NONE (null = 고르지 않음)
 * @param primaryMeasure 하루 1회 미만일 때 주로 재는 쪽 FASTING · POST_MEAL (null = 고르지 않음)
 * @param usesMedication 복약 기능 사용 (null = 아직 답하지 않음)
 */
public record RoutineSettings(LocalTime wake, LocalTime fasting, LocalTime breakfast, LocalTime lunch,
		LocalTime dinner, LocalTime bed, List<String> alarmMeals, String measureFrequency, String diabetesType,
		String primaryMeasure, Boolean usesMedication) {

	public RoutineSettings {
		alarmMeals = List.copyOf(alarmMeals);
	}

}
