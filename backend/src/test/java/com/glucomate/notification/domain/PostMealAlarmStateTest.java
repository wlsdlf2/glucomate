package com.glucomate.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 식후 측정 알림 예약 상태 (14번). 판단(시각 계산 · 페어링 · 이미 지났는지)은 record가 끝냈으므로 받은 그대로 적용하되,
 * 이벤트가 늦게 · 거꾸로 와도 최종 상태가 유지되도록 순번으로 거른다.
 */
@DisplayName("식후 측정 알림 예약 상태")
class PostMealAlarmStateTest {

	static final Instant AT_10_30 = Instant.parse("2026-12-16T01:30:00Z");

	static final Instant AT_10_45 = Instant.parse("2026-12-16T01:45:00Z");

	@Test
	@DisplayName("처음 받은 예약은 적용된다")
	void firstSchedule() {
		assertThat(PostMealAlarmState.NONE.receive(AT_10_30, 1))
			.isEqualTo(new PostMealAlarmState(AT_10_30, 1));
	}

	@Test
	@DisplayName("처음 받은 이벤트가 취소여도 순번은 남는다 (늦게 온 옛 예약을 무시할 수 있게)")
	void firstCancelKeepsSequence() {
		assertThat(PostMealAlarmState.NONE.receive(null, 2)).isEqualTo(new PostMealAlarmState(null, 2));
	}

	@Test
	@DisplayName("받은 순번이 저장된 순번보다 크면 적용된다 (재예약)")
	void newerApplied() {
		assertThat(new PostMealAlarmState(AT_10_30, 1).receive(AT_10_45, 2))
			.isEqualTo(new PostMealAlarmState(AT_10_45, 2));
	}

	@ParameterizedTest(name = "저장 3, 받음 {0}")
	@ValueSource(longs = { 3, 2, 1 })
	@DisplayName("받은 순번이 저장된 순번과 같거나 작으면 무시된다")
	void staleIgnored(long received) {
		var current = new PostMealAlarmState(AT_10_30, 3);

		assertThat(current.receive(AT_10_45, received)).isEqualTo(current);
	}

	@Test
	@DisplayName("취소는 시각만 없애고 순번은 남긴다")
	void cancelKeepsSequence() {
		assertThat(new PostMealAlarmState(AT_10_30, 1).receive(null, 2)).isEqualTo(new PostMealAlarmState(null, 2));
	}

	@Test
	@DisplayName("취소 뒤에 옛 예약이 도착해도 알림이 되살아나지 않는다")
	void staleScheduleAfterCancel() {
		var canceled = new PostMealAlarmState(AT_10_30, 1).receive(null, 2);

		assertThat(canceled.receive(AT_10_30, 1)).isEqualTo(new PostMealAlarmState(null, 2));
	}

	@Test
	@DisplayName("알림 시각이 있으면 예약됨, 없으면 예약 없음")
	void scheduled() {
		assertThat(new PostMealAlarmState(AT_10_30, 1).scheduled()).isTrue();
		assertThat(new PostMealAlarmState(null, 2).scheduled()).isFalse();
		assertThat(PostMealAlarmState.NONE.scheduled()).isFalse();
	}

}
