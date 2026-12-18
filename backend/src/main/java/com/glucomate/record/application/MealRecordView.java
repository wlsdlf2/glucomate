package com.glucomate.record.application;

import java.time.Instant;

import com.glucomate.record.domain.meal.CarbsLevel;
import com.glucomate.record.domain.meal.MealSource;
import com.glucomate.record.domain.meal.MealType;

/**
 * 식사 기록 응답. postMealAlarmAt은 식후 측정 알림 시각이고, 이미 지났으면 null. version은 수정 요청에 그대로 보낸다.
 */
public record MealRecordView(long id, MealType mealType, Instant eatenAt, String menuText, Integer carbsG,
		CarbsLevel carbsLevel, MealSource source, Instant postMealAlarmAt, long version) {

}
