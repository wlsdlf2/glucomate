package com.glucomate.record.domain.exercise;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("운동 기록 입력 규칙")
class ExerciseRecordPolicyTest {

	/** 운동 시간 1~600분 (가정값), 미래 시각은 서버 시각 + 5분까지 */
	final ExerciseRecordPolicy policy = new ExerciseRecordPolicy(new ExerciseLimits(1, 600, Duration.ofMinutes(5)));

	static final Instant NOW = Instant.parse("2026-12-14T11:00:00Z");

	static final Instant PAST = NOW.minus(Duration.ofHours(1));

	@Nested
	@DisplayName("운동 시간 (1~600분)")
	class DurationRange {

		@ParameterizedTest(quoteTextArguments = false, name = "{0}분은 저장할 수 있다")
		@ValueSource(ints = { 1, 600 })
		void accepted(int minutes) {
			assertThat(policy.violations(exercise(PAST, minutes, null), NOW)).isEmpty();
		}

		@ParameterizedTest(quoteTextArguments = false, name = "{0}분은 운동 시간 범위 위반")
		@ValueSource(ints = { 0, 601 })
		void rejected(int minutes) {
			assertThat(policy.violations(exercise(PAST, minutes, null), NOW))
				.containsExactly(new ExerciseViolation("durationMin", ExerciseRule.DURATION_OUT_OF_RANGE));
		}

	}

	@Nested
	@DisplayName("미래 시각 (서버 시각 + 5분까지)")
	class Future {

		@Test
		@DisplayName("시작 시각이 서버 시각 + 5분이면 저장할 수 있다 (기기 시계 오차)")
		void startedAtTolerance() {
			assertThat(policy.violations(exercise(NOW.plus(Duration.ofMinutes(5)), 30, null), NOW)).isEmpty();
		}

		@Test
		@DisplayName("시작 시각이 서버 시각 + 5분 1초이면 미래 시각 위반")
		void startedAtBeyondTolerance() {
			assertThat(policy.violations(exercise(NOW.plusSeconds(301), 30, null), NOW))
				.containsExactly(new ExerciseViolation("startedAt", ExerciseRule.IN_FUTURE));
		}

		@Test
		@DisplayName("끝나는 시각이 미래여도 시작 시각이 지났으면 저장할 수 있다 (운동 중 기록)")
		void endsInFuture() {
			assertThat(policy.violations(exercise(NOW.minus(Duration.ofMinutes(10)), 60, null), NOW)).isEmpty();
		}

		@Test
		@DisplayName("기기 입력 시각이 서버 시각 + 5분 1초이면 미래 시각 위반")
		void recordedAtBeyondTolerance() {
			assertThat(policy.violations(exercise(PAST, 30, NOW.plusSeconds(301)), NOW))
				.containsExactly(new ExerciseViolation("recordedAt", ExerciseRule.IN_FUTURE));
		}

	}

	@Test
	@DisplayName("여러 항목이 틀리면 모두 알려준다")
	void allViolations() {
		assertThat(policy.violations(exercise(NOW.plusSeconds(301), 0, null), NOW)).containsExactlyInAnyOrder(
				new ExerciseViolation("startedAt", ExerciseRule.IN_FUTURE),
				new ExerciseViolation("durationMin", ExerciseRule.DURATION_OUT_OF_RANGE));
	}

	static ExerciseInput exercise(Instant startedAt, int minutes, Instant recordedAt) {
		return new ExerciseInput(ExerciseKind.WALK, startedAt, minutes, ExerciseIntensity.MODERATE, recordedAt);
	}

}
