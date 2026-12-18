package com.glucomate.reward.domain;

/**
 * 사용자마다 다른 종류별 상한.
 *
 * @param pairMeals 짝 완성 별사탕을 줄 끼니 수 (측정 빈도 맞춤의 대상 끼니 수)
 * @param medicationTimes 복약 시점 수
 */
public record UserLimits(int pairMeals, int medicationTimes) {

	/** 측정 빈도 맞춤 표의 '고른 끼니 1개' */
	static final int CHOSEN_MEAL = 1;

	/** 측정 빈도 맞춤 표의 '기록한 모든 끼니': 아침 · 점심 · 저녁 (간식은 짝 보상 대상 아님) */
	static final int EVERY_MEAL = 3;

	/**
	 * @param everyMeal 측정 빈도가 '하루 3회 이상' · 'CGM'이라 모든 끼니가 대상인지 (빈도 값은 user 모듈이 정한다)
	 */
	public static int pairMealsFor(boolean everyMeal) {
		return everyMeal ? EVERY_MEAL : CHOSEN_MEAL;
	}

}
