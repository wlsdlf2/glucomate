package com.glucomate.record.domain.meal;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * 식후 측정 알림 시각 규칙. Spring · DB에 의존하지 않는다.
 */
public class PostMealAlarmPolicy {

	/**
	 * 식사 시각 + 식후 알림 시간. 이미 지났거나 지금과 같으면 보내지 않는다(빈 값).
	 */
	public Optional<Instant> alarmAt(Instant eatenAt, Duration alarmAfter, Instant now) {
		var alarm = eatenAt.plus(alarmAfter);
		return alarm.isAfter(now) ? Optional.of(alarm) : Optional.empty();
	}

}
