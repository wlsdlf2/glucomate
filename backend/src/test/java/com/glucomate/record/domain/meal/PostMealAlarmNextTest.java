package com.glucomate.record.domain.meal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 짝 결과를 넣은 식후 알림 다음 상태. 짝이 있으면 알림 없음. 짝이 풀렸거나 식사 시각이 바뀌면 지금 프로필 알림 시간으로 다시
 * 계산(이미 지났으면 없음). 둘 다 아니면 저장된 상태 그대로.
 */
@DisplayName("식후 알림 다음 상태")
class PostMealAlarmNextTest {

	final PostMealAlarmPolicy policy = new PostMealAlarmPolicy();

	static final Instant EATEN_AT = Instant.parse("2026-12-16T00:00:00Z");

	static final Duration TWO_HOURS = Duration.ofMinutes(120);

	/** 알림 시각(02:00Z)보다 30분 전 */
	static final Instant NOW = Instant.parse("2026-12-16T01:30:00Z");

	static final PostMealAlarm SCHEDULED = new PostMealAlarm(EATEN_AT.plus(TWO_HOURS), 1);

	static final PostMealAlarm CANCELLED = new PostMealAlarm(null, 2);

	@Test
	@DisplayName("짝이 생기면 알림을 없애고 순번을 1 올린다")
	void pairedCancels() {
		var next = policy.next(SCHEDULED, situation(false, false, true), TWO_HOURS, NOW);

		assertThat(next).isEqualTo(new PostMealAlarm(null, 2));
	}

	@Test
	@DisplayName("짝이 그대로 있으면 알림 없음 그대로, 순번도 그대로")
	void stillPaired() {
		var next = policy.next(CANCELLED, situation(false, true, true), TWO_HOURS, NOW);

		assertThat(next).isEqualTo(CANCELLED);
	}

	@Test
	@DisplayName("식사 시각이 바뀌어도 짝이 있으면 알림 없음")
	void eatenAtChangedButPaired() {
		var next = policy.next(SCHEDULED, situation(true, false, true), TWO_HOURS, NOW);

		assertThat(next.alarmAt()).isNull();
	}

	@Test
	@DisplayName("짝이 풀리면 지금 프로필 알림 시간으로 다시 예약하고 순번을 1 올린다")
	void unpairedReschedules() {
		var next = policy.next(CANCELLED, situation(false, true, false), Duration.ofMinutes(150), NOW);

		assertThat(next).isEqualTo(new PostMealAlarm(EATEN_AT.plus(Duration.ofMinutes(150)), 3));
	}

	@Test
	@DisplayName("짝이 풀렸는데 알림 시각이 이미 지났으면 알림 없음 그대로, 순번도 그대로")
	void unpairedButPassed() {
		var later = EATEN_AT.plus(TWO_HOURS).plusSeconds(1);

		var next = policy.next(CANCELLED, situation(false, true, false), TWO_HOURS, later);

		assertThat(next).isEqualTo(CANCELLED);
	}

	@Test
	@DisplayName("짝이 없고 식사 시각이 바뀌면 새 식사 시각으로 다시 계산한다")
	void eatenAtChangedUnpaired() {
		var moved = EATEN_AT.plus(Duration.ofMinutes(15));

		var next = policy.next(SCHEDULED, new MealAlarmSituation(moved, true, false, false), TWO_HOURS, NOW);

		assertThat(next).isEqualTo(new PostMealAlarm(moved.plus(TWO_HOURS), 2));
	}

	// 결정(10번): 프로필 알림 시간을 바꿔도 이미 저장한 식사의 알림은 식사 시각이 바뀔 때만 다시 계산
	@Test
	@DisplayName("짝이 없고 식사 시각도 그대로면 프로필 알림 시간이 바뀌었어도 저장된 상태 그대로")
	void nothingChanged() {
		var next = policy.next(SCHEDULED, situation(false, false, false), Duration.ofMinutes(90), NOW);

		assertThat(next).isEqualTo(SCHEDULED);
	}

	@Test
	@DisplayName("새 식사(순번 0)는 식사 시각이 바뀐 것으로 보고 계산한다")
	void newMeal() {
		var next = policy.next(new PostMealAlarm(null, 0), situation(true, false, false), TWO_HOURS, NOW);

		assertThat(next).isEqualTo(new PostMealAlarm(EATEN_AT.plus(TWO_HOURS), 1));
	}

	static MealAlarmSituation situation(boolean eatenAtChanged, boolean pairedBefore, boolean pairedNow) {
		return new MealAlarmSituation(EATEN_AT, eatenAtChanged, pairedBefore, pairedNow);
	}

}
