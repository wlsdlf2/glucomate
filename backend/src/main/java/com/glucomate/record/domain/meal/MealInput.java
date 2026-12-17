package com.glucomate.record.domain.meal;

import java.time.Instant;

/**
 * 식사 기록 요청 값. menuText · carbsG · carbsLevel · source · recordedAt은 비어 있을 수 있다.
 * source가 비어 있으면 저장할 때 APP으로 채운다.
 */
public record MealInput(MealType mealType, Instant eatenAt, String menuText, Integer carbsG, CarbsLevel carbsLevel,
		MealSource source, Instant recordedAt) {

}
