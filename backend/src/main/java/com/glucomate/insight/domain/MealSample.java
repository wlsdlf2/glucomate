package com.glucomate.insight.domain;

import java.time.Instant;

/**
 * 계산에 쓰는 식사 하나. 탄수는 정도와 g 중 최대 하나, 메뉴는 즐겨찾기로 묶인 것. riseMgDl은 식전 · 식후가 모두 있는 짝의
 * 상승폭(없으면 null), afterMgDl은 식후 값(짝이 없으면 null).
 */
public record MealSample(MealKind mealType, Instant eatenAt, CarbsLevel carbsLevel, Integer carbsG, Long menuId,
		String menuName, Integer riseMgDl, Integer afterMgDl, boolean exerciseAfterMeal) {

	boolean hasRise() {
		return riseMgDl != null;
	}

}
