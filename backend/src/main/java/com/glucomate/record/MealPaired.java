package com.glucomate.record;

import java.time.Instant;

/**
 * 식사에 식후 값이 연결돼 짝이 새로 생겼다. 짝이 풀렸다가 다시 생기면 다시 발행한다 (보상은 PAIR:{식사ID}로 한 번만).
 *
 * <p>
 * 혈당 수치 · 상승폭은 담지 않는다: 보상 등 받는 쪽이 수치에 따라 달라지는 코드를 만들 수 없게.
 *
 * @param mealType BREAKFAST / LUNCH / DINNER / SNACK
 */
public record MealPaired(long mealRecordId, long userId, String mealType, Instant eatenAt) {

}
