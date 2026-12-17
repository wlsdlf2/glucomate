package com.glucomate.record.domain.glucose;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("혈당 기록 입력 규칙")
class GlucoseRecordPolicyTest {

	/** 설정값 표: 혈당 20~600, 메모 200자, 미래 시각은 서버 시각 + 5분까지 */
	final GlucoseRecordPolicy policy = new GlucoseRecordPolicy(new RecordLimits(20, 600, 200, Duration.ofMinutes(5)));

	static final Instant NOW = Instant.parse("2026-12-14T11:00:00Z");

	static final Instant PAST = NOW.minus(Duration.ofHours(1));

	@Nested
	@DisplayName("수치 (20~600)")
	class Value {

		@ParameterizedTest(quoteTextArguments = false, name = "{0} mg/dL은 저장할 수 있다")
		@ValueSource(ints = { 20, 600 })
		void accepted(int value) {
			assertThat(policy.violations(input(value, PAST, null, null), NOW)).isEmpty();
		}

		@ParameterizedTest(quoteTextArguments = false, name = "{0} mg/dL은 GLUCOSE_VALUE_OUT_OF_RANGE")
		@ValueSource(ints = { 19, 601 })
		void rejected(int value) {
			assertThat(policy.violations(input(value, PAST, null, null), NOW))
					.containsExactly(new Violation("valueMgDl", "GLUCOSE_VALUE_OUT_OF_RANGE"));
		}

	}

	@Nested
	@DisplayName("메모 (200자)")
	class Memo {

		@Test
		@DisplayName("200자는 저장할 수 있다")
		void at200() {
			assertThat(policy.violations(input(120, PAST, "가".repeat(200), null), NOW)).isEmpty();
		}

		@Test
		@DisplayName("201자는 MEMO_TOO_LONG")
		void at201() {
			assertThat(policy.violations(input(120, PAST, "가".repeat(201), null), NOW))
					.containsExactly(new Violation("memo", "MEMO_TOO_LONG"));
		}

		@Test
		@DisplayName("이모지 200개는 200자로 센다 (저장할 수 있다)")
		void emojiCountsAsOneCharacter() {
			assertThat(policy.violations(input(120, PAST, "🍚".repeat(200), null), NOW)).isEmpty();
		}

		@Test
		@DisplayName("메모는 비워도 된다")
		void noMemo() {
			assertThat(policy.violations(input(120, PAST, null, null), NOW)).isEmpty();
		}

	}

	@Nested
	@DisplayName("미래 시각 (서버 시각 + 5분까지)")
	class Future {

		@Test
		@DisplayName("측정 시각이 서버 시각 + 5분이면 저장할 수 있다 (기기 시계 오차)")
		void measuredAtTolerance() {
			assertThat(policy.violations(input(120, NOW.plus(Duration.ofMinutes(5)), null, null), NOW)).isEmpty();
		}

		@Test
		@DisplayName("측정 시각이 서버 시각 + 5분 1초면 RECORDED_AT_IN_FUTURE")
		void measuredAtBeyond() {
			assertThat(policy.violations(input(120, NOW.plus(Duration.ofSeconds(301)), null, null), NOW))
					.containsExactly(new Violation("measuredAt", "RECORDED_AT_IN_FUTURE"));
		}

		@Test
		@DisplayName("기기 입력 시각(recordedAt)이 서버 시각 + 5분이면 저장할 수 있다")
		void recordedAtTolerance() {
			assertThat(policy.violations(input(120, PAST, null, NOW.plus(Duration.ofMinutes(5))), NOW)).isEmpty();
		}

		@Test
		@DisplayName("기기 입력 시각(recordedAt)이 서버 시각 + 5분 1초면 RECORDED_AT_IN_FUTURE")
		void recordedAtBeyond() {
			assertThat(policy.violations(input(120, PAST, null, NOW.plus(Duration.ofSeconds(301))), NOW))
					.containsExactly(new Violation("recordedAt", "RECORDED_AT_IN_FUTURE"));
		}

	}

	@Test
	@DisplayName("여러 항목이 틀리면 모두 알려준다")
	void reportsAll() {
		var input = input(19, NOW.plus(Duration.ofHours(1)), "가".repeat(201), null);

		assertThat(policy.violations(input, NOW)).containsExactlyInAnyOrder(
				new Violation("valueMgDl", "GLUCOSE_VALUE_OUT_OF_RANGE"),
				new Violation("measuredAt", "RECORDED_AT_IN_FUTURE"),
				new Violation("memo", "MEMO_TOO_LONG"));
	}

	private static GlucoseInput input(int value, Instant measuredAt, String memo, Instant recordedAt) {
		return new GlucoseInput(value, measuredAt, GlucoseContext.AFTER_MEAL, memo, recordedAt);
	}

}
