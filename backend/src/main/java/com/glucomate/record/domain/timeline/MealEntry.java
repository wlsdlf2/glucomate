package com.glucomate.record.domain.timeline;

import java.time.Instant;

/**
 * 타임라인에 넣을 식사. 짝의 식전 · 식후 혈당 ID는 같은 날이면 혈당 항목으로 반복하지 않기 위해 받는다.
 *
 * @param beforeGlucoseId 짝의 식전 값. 없으면 null
 * @param afterGlucoseId 짝의 식후 값. 짝이 없으면 null
 */
public record MealEntry(long id, Instant eatenAt, Long beforeGlucoseId, Long afterGlucoseId) {

}
