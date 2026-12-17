package com.glucomate.record;

import java.time.Instant;

/**
 * 식사의 식후 측정 알림 상태가 바뀌었다. 요청마다 최종 상태를 한 번만 발행한다.
 *
 * <p>
 * 받는 쪽(notification)은 이미 받은 순번 이하면 무시한다. 순번은 식사마다 1부터 1씩 늘어난다.
 *
 * @param alarmAt 알림 시각. null이면 알림 없음(취소)
 * @param sequence 식사별 순번
 */
public record PostMealAlarmChanged(long mealRecordId, long userId, Instant alarmAt, long sequence) {

}
