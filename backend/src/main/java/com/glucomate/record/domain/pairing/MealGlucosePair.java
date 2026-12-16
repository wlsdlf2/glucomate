package com.glucomate.record.domain.pairing;

/**
 * 식사 하나와 연결된 식전 · 식후 혈당.
 *
 * @param before 식전 값. 없으면 null
 * @param after 식후 값. 항상 있음 (식후 값이 없으면 페어를 만들지 않는다)
 * @param riseMgDl 상승폭 = 식후 - 식전. 식전 값이 없으면 null
 */
public record MealGlucosePair(long mealId, GlucoseReading before, GlucoseReading after, Integer riseMgDl) {
}
