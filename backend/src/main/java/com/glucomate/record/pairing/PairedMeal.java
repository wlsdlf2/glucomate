package com.glucomate.record.pairing;

import java.time.Instant;

/**
 * 혈당을 식후 값으로 쓰는 식사 (pairedMealId 고르기용).
 */
public record PairedMeal(long glucoseId, long mealRecordId, Instant eatenAt) {

}
