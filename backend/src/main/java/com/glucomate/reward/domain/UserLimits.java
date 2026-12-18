package com.glucomate.reward.domain;

import java.util.Set;

/**
 * 사용자마다 다른 종류별 상한.
 *
 * @param pairMeals 짝 완성 별사탕을 줄 끼니 수 (측정 빈도 맞춤의 대상 끼니 수)
 * @param medicationTimes 복약 시점 수
 */
public record UserLimits(int pairMeals, int medicationTimes) {

	private static final Set<String> ALL_MEALS = Set.of("DAILY_3_PLUS", "CGM");

	/** 측정 빈도 맞춤 표: '하루 3회 이상' · 'CGM'은 기록한 모든 끼니(3), 나머지는 고른 끼니 1개 */
	public static int pairMealsFor(String measureFrequency) {
		return ALL_MEALS.contains(measureFrequency) ? 3 : 1;
	}

}
