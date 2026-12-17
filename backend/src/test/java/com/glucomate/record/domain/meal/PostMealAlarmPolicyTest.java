package com.glucomate.record.domain.meal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("식후 측정 알림 시각")
class PostMealAlarmPolicyTest {

	final PostMealAlarmPolicy policy = new PostMealAlarmPolicy();

	static final Instant EATEN_AT = Instant.parse("2026-12-14T09:05:00Z");

	static final Duration TWO_HOURS = Duration.ofMinutes(120);

	@Test
	@DisplayName("식사 직후 기록하면 식사 시각 + 120분에 알림")
	void defaultTwoHours() {
		var now = EATEN_AT.plus(Duration.ofMinutes(5));
		assertThat(policy.alarmAt(EATEN_AT, TWO_HOURS, now)).contains(Instant.parse("2026-12-14T11:05:00Z"));
	}

	@Test
	@DisplayName("식후 알림 시간을 90분으로 바꾼 사용자는 식사 시각 + 90분에 알림")
	void customMinutes() {
		var now = EATEN_AT.plus(Duration.ofMinutes(5));
		assertThat(policy.alarmAt(EATEN_AT, Duration.ofMinutes(90), now))
			.contains(Instant.parse("2026-12-14T10:35:00Z"));
	}

	@Test
	@DisplayName("알림 시각까지 1초 남았으면 알림")
	void oneSecondBefore() {
		var alarm = EATEN_AT.plus(TWO_HOURS);
		assertThat(policy.alarmAt(EATEN_AT, TWO_HOURS, alarm.minusSeconds(1))).contains(alarm);
	}

	@Test
	@DisplayName("알림 시각이 지금과 같으면 알림 없음 (이미 지난 것으로 본다)")
	void exactlyNow() {
		assertThat(policy.alarmAt(EATEN_AT, TWO_HOURS, EATEN_AT.plus(TWO_HOURS))).isEmpty();
	}

	@Test
	@DisplayName("알림 시각이 1초라도 지났으면 알림 없음")
	void oneSecondAfter() {
		assertThat(policy.alarmAt(EATEN_AT, TWO_HOURS, EATEN_AT.plus(TWO_HOURS).plusSeconds(1))).isEmpty();
	}

	@Test
	@DisplayName("3시간 전 식사를 나중에 기록하면 알림 없음")
	void recordedLate() {
		assertThat(policy.alarmAt(EATEN_AT, TWO_HOURS, EATEN_AT.plus(Duration.ofHours(3)))).isEmpty();
	}

}
