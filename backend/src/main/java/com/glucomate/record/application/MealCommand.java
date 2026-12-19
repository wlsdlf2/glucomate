package com.glucomate.record.application;

import java.time.Instant;
import java.util.UUID;

import com.glucomate.record.domain.meal.CarbsLevel;
import com.glucomate.record.domain.meal.MealSource;
import com.glucomate.record.domain.meal.MealType;

/**
 * 식사 기록 요청. source가 비어 있으면 APP, recordedAt(기기에 입력한 시각)이 비어 있으면 서버가 받은 시각을 쓴다.
 * missionId(식사를 넣은 실험)는 검증하지 않고 저장한다: 자기 실험인지는 mission이 따진다.
 */
public record MealCommand(UUID clientRequestId, MealType mealType, Instant eatenAt, String menuText, Integer carbsG,
		CarbsLevel carbsLevel, MealSource source, Instant recordedAt, Long missionId) {

}
