package com.glucomate.record.domain.fasting;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.glucomate.record.domain.query.QueryRule;
import com.glucomate.record.domain.query.QueryViolation;

@DisplayName("공복 조회 기간 (날짜, from · to 모두 포함, 최대 92일)")
class FastingQueryPolicyTest {

	/** glucomate.fasting.query-max-days = 92 (가정값) */
	final FastingQueryPolicy policy = new FastingQueryPolicy(92);

	static final LocalDate FROM = LocalDate.of(2026, 12, 1);

	@Test
	@DisplayName("from과 to가 같은 날이면 하루를 조회할 수 있다")
	void oneDay() {
		assertThat(policy.violations(FROM, FROM)).isEmpty();
	}

	@Test
	@DisplayName("to가 from보다 앞이면 기간 위반 (항목 to)")
	void reversed() {
		assertThat(policy.violations(FROM, FROM.minusDays(1)))
			.containsExactly(new QueryViolation("to", QueryRule.PERIOD_INVALID));
	}

	// 경계: 92일 허용 · 93일 거부 (from · to 포함해 센 날 수)
	@ParameterizedTest(name = "{0}일은 조회할 수 있다")
	@ValueSource(ints = { 2, 92 })
	@DisplayName("최대 92일까지 조회할 수 있다")
	void withinMax(int days) {
		assertThat(policy.violations(FROM, FROM.plusDays(days - 1))).isEmpty();
	}

	@Test
	@DisplayName("93일이면 기간이 너무 길다 (항목 to)")
	void tooLong() {
		assertThat(policy.violations(FROM, FROM.plusDays(92)))
			.containsExactly(new QueryViolation("to", QueryRule.PERIOD_TOO_LONG));
	}

	// PR #26 리뷰: 다음 날 00:00을 만들 수 없어 500이 되던 날짜
	@Test
	@DisplayName("to가 표현할 수 있는 마지막 날짜(+999999999-12-31)면 날짜 범위 위반 (항목 to)")
	void lastRepresentableDate() {
		assertThat(policy.violations(LocalDate.MAX, LocalDate.MAX))
			.containsExactly(new QueryViolation("to", QueryRule.DATE_OUT_OF_RANGE));
	}

}
