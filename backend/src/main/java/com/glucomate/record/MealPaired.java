package com.glucomate.record;

import java.time.Instant;

/**
 * 식사에 식후 값이 연결돼 짝이 새로 생겼다. 짝이 풀렸다가 다시 생기면 다시 발행한다 (보상은 PAIR:{식사ID}로 한 번만).
 *
 * <p>
 * 혈당 수치 · 상승폭은 담지 않는다: 보상 등 받는 쪽이 수치에 따라 달라지는 코드를 만들 수 없게.
 *
 * @param mealType BREAKFAST / LUNCH / DINNER / SNACK
 * @param completedAt 짝을 완성한 식후 측정 시각
 * @param recordedAt 식사와 식후 값 중 늦게 기기에 입력한 시각 (짝이 완성된 입력)
 * @param receivedAt 짝을 계산한 서버 시각. 보상의 몰아 적기 · 기기 시계 판정에 쓴다
 */
public record MealPaired(long mealRecordId, long userId, String mealType, Instant eatenAt, Instant completedAt,
		Instant recordedAt, Instant receivedAt) {

}
