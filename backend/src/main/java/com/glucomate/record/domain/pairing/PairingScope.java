package com.glucomate.record.domain.pairing;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * 기록이 바뀌었을 때 짝을 다시 계산할 식사의 범위 (식사 시각 기준). 바뀌기 전 · 후 시각 모두로 구해야 한다.
 * Spring · DB에 의존하지 않는다.
 *
 * @param exerciseWindow 식후 운동 창 (glucomate.exercise.after-meal-window-minutes)
 */
public record PairingScope(PairingPolicy policy, Duration exerciseWindow) {

	/** 이 시각의 혈당을 식후 값(150분 전까지 먹은 식사) 또는 식전 값(30분 뒤까지 먹은 식사)으로 쓸 수 있는 식사 */
	public TimeRange mealsAffectedByGlucose(Instant measuredAt) {
		return TimeRange.closed(measuredAt.minus(policy.afterMax()), measuredAt.plus(policy.beforeWindow()));
	}

	/** 이 시각에 시작한 운동이 식후 운동이 되는 식사 */
	public TimeRange mealsAffectedByExercise(Instant startedAt) {
		return TimeRange.closed(startedAt.minus(exerciseWindow), startedAt);
	}

	/** 이 시각의 식사 자신과, 이 식사가 '사이에 다른 식사'가 될 수 있는 앞 식사 */
	public TimeRange mealsAffectedByMeal(Instant eatenAt) {
		return TimeRange.closed(eatenAt.minus(policy.afterMax()), eatenAt);
	}

	/** 이 시각이 속한 날(사용자 타임존) 전체. 공복 값 · 같은 날 식사가 바뀌면 그날 아침 식사를 다시 계산한다 */
	public TimeRange day(Instant at, ZoneId zone) {
		var date = at.atZone(zone).toLocalDate();
		return new TimeRange(date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant());
	}

}
