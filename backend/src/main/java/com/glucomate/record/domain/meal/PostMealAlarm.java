package com.glucomate.record.domain.meal;

import java.time.Instant;
import java.util.Objects;

/**
 * 식사의 식후 측정 알림 상태: 지금의 알림 시각(없으면 null)과 순번. 상태가 바뀔 때만 순번이 1 늘고,
 * 그때 PostMealAlarmChanged를 발행한다. Spring · DB에 의존하지 않는다.
 */
public record PostMealAlarm(Instant alarmAt, long sequence) {

	/** 알림 시각을 바꾼다. 같은 시각(없음 → 없음 포함)이면 그대로 */
	public PostMealAlarm changeTo(Instant newAlarmAt) {
		if (Objects.equals(alarmAt, newAlarmAt)) {
			return this;
		}
		return new PostMealAlarm(newAlarmAt, sequence + 1);
	}

	/** 알림을 없앤다 (식사 삭제). 이미 없으면 그대로 */
	public PostMealAlarm cancel() {
		return changeTo(null);
	}

}
