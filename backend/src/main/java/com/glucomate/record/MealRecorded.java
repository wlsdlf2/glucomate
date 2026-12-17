package com.glucomate.record;

import java.time.Instant;

/**
 * 식사 기록을 새로 저장했다. 같은 clientRequestId로 다시 보낸 요청에서는 발행하지 않는다.
 *
 * <p>
 * 메뉴 · 탄수화물은 담지 않는다. 받는 쪽(보상 등)은 행동만 보고, 무엇을 먹었는지에 따라 달라지지 않게.
 *
 * @param mealType BREAKFAST / LUNCH / DINNER / SNACK
 * @param source APP / NOTIFICATION
 */
public record MealRecorded(long recordId, long userId, String mealType, Instant eatenAt, String source) {

}
