package com.glucomate.record.domain.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("기록 목록 조회 조건")
class RecordQueryPolicyTest {

	/** 기본 20건, 최대 100건 */
	final RecordQueryPolicy policy = new RecordQueryPolicy(new PageLimits(20, 100));

	static final Instant FROM = Instant.parse("2026-12-15T15:00:00Z");

	static final Instant TO = FROM.plus(Duration.ofDays(1));

	static final String VALID_CURSOR = new RecordCursor(FROM.plusSeconds(60), 7).encode();

	@Nested
	@DisplayName("기간 (from 포함 · to 제외)")
	class Period {

		@Test
		@DisplayName("to가 from보다 1초 뒤면 조회할 수 있다")
		void oneSecond() {
			assertThat(policy.violations(FROM, FROM.plusSeconds(1), null, null)).isEmpty();
		}

		@Test
		@DisplayName("to가 from과 같으면 기간 위반 (빈 기간)")
		void same() {
			assertThat(policy.violations(FROM, FROM, null, null))
				.containsExactly(new QueryViolation("to", QueryRule.PERIOD_INVALID));
		}

		@Test
		@DisplayName("to가 from보다 앞이면 기간 위반")
		void reversed() {
			assertThat(policy.violations(TO, FROM, null, null))
				.containsExactly(new QueryViolation("to", QueryRule.PERIOD_INVALID));
		}

		@Test
		@DisplayName("기간 길이에는 상한이 없다 (페이지로 나눠 읽음)")
		void noMaxLength() {
			assertThat(policy.violations(FROM, FROM.plus(Duration.ofDays(3650)), null, null)).isEmpty();
		}

	}

	@Nested
	@DisplayName("페이지 크기 (1~100, 기본 20)")
	class Size {

		@ParameterizedTest(quoteTextArguments = false, name = "{0}건은 조회할 수 있다")
		@ValueSource(ints = { 1, 100 })
		void accepted(int size) {
			assertThat(policy.violations(FROM, TO, size, null)).isEmpty();
			assertThat(policy.sizeOf(size)).isEqualTo(size);
		}

		@ParameterizedTest(quoteTextArguments = false, name = "{0}건은 크기 위반")
		@ValueSource(ints = { 0, 101, -1 })
		void rejected(int size) {
			assertThat(policy.violations(FROM, TO, size, null))
				.containsExactly(new QueryViolation("size", QueryRule.SIZE_OUT_OF_RANGE));
		}

		@Test
		@DisplayName("보내지 않으면 20건")
		void defaultSize() {
			assertThat(policy.violations(FROM, TO, null, null)).isEmpty();
			assertThat(policy.sizeOf(null)).isEqualTo(20);
		}

	}

	@Nested
	@DisplayName("커서")
	class Cursor {

		@Test
		@DisplayName("서버가 내려준 커서는 조회할 수 있다")
		void valid() {
			assertThat(policy.violations(FROM, TO, null, VALID_CURSOR)).isEmpty();
		}

		@Test
		@DisplayName("형식이 틀린 커서는 커서 위반")
		void invalid() {
			assertThat(policy.violations(FROM, TO, null, "!!!"))
				.containsExactly(new QueryViolation("cursor", QueryRule.CURSOR_INVALID));
		}

	}

	@Test
	@DisplayName("여러 조건이 틀리면 모두 알려준다")
	void all() {
		assertThat(policy.violations(TO, FROM, 0, "!!!")).containsExactlyInAnyOrder(
				new QueryViolation("to", QueryRule.PERIOD_INVALID),
				new QueryViolation("size", QueryRule.SIZE_OUT_OF_RANGE),
				new QueryViolation("cursor", QueryRule.CURSOR_INVALID));
	}

}
