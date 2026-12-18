package com.glucomate.record.domain.fasting;

import java.time.Duration;

/**
 * 공복 판정 기준값. 값은 설정값 표의 glucomate.fasting.* 키에서 온다.
 *
 * @param minSinceMeal 마지막 식사 후 이 시간 이상 지났으면 공복을 제안한다 (포함)
 */
public record FastingPolicy(Duration minSinceMeal) {

}
