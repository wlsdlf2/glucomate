package com.glucomate.record.application;

import java.time.Instant;

import com.glucomate.record.domain.meal.CarbsLevel;
import com.glucomate.record.domain.meal.MealType;

/**
 * 식사 기록 수정 요청: 수정 가능한 항목 전체와 앱이 읽어 온 version. 메뉴 · 탄수화물이 비어 있으면 비운다.
 */
public record MealUpdate(long version, MealType mealType, Instant eatenAt, String menuText, Integer carbsG,
		CarbsLevel carbsLevel) {

}
