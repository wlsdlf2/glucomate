package com.glucomate.record.domain.meal;

import java.time.Instant;

/**
 * 식사 기록 요청 값. menuText · carbsG · carbsLevel · recordedAt은 비어 있을 수 있다.
 */
public record MealInput(MealType mealType, Instant eatenAt, String menuText, Integer carbsG, CarbsLevel carbsLevel,
		MealSource source, Instant recordedAt) {

}
