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

	/**
	 * 짝 결과를 넣은 다음 알림 상태. 짝이 있으면 알림 없음. 짝이 풀렸거나 식사 시각이 바뀌면(새 식사 포함) 지금의 알림
	 * 시간으로 다시 계산. 둘 다 아니면 저장된 상태 그대로 (프로필 알림 시간을 바꿔도 이미 저장한 식사는 그대로).
	 */
	public PostMealAlarm next(PostMealAlarm current, MealAlarmSituation situation, Duration alarmAfter, Instant now) {
		if (situation.pairedNow()) {
			return current.cancel();
		}
		if (situation.pairedBefore() || situation.eatenAtChanged()) {
			return current.changeTo(alarmAt(situation.eatenAt(), alarmAfter, now).orElse(null));
		}
		return current;
	}

}
