package com.glucomate.record.domain.pairing;

import java.time.Instant;

import com.glucomate.record.domain.MealType;

/**
 * 페어링에 필요한 식사 정보. eatenAt은 실제 식사 시각이다.
 */
public record Meal(long id, MealType type, Instant eatenAt) {
}
