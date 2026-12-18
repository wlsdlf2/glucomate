package com.glucomate.record.domain.meal;

import java.time.Instant;

/**
 * 식후 알림 다음 상태를 정하는 데 필요한 식사의 상황.
 *
 * @param eatenAt 지금의 식사 시각
 * @param eatenAtChanged 이번 요청에서 식사 시각이 바뀌었는지 (새 식사 포함)
 * @param pairedBefore 이번 요청 전에 짝(식후 값)이 있었는지
 * @param pairedNow 지금 짝이 있는지
 */
public record MealAlarmSituation(Instant eatenAt, boolean eatenAtChanged, boolean pairedBefore, boolean pairedNow) {

}
