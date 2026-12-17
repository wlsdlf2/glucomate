package com.glucomate.record.domain.glucose;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("안내 코드")
class SafetyNoticePolicyTest {

	/** 설정값 표 6절: 70 미만 낮은 수치, 300 이상 매우 높은 수치 (의료 검토 대상) */
	final SafetyNoticePolicy policy = new SafetyNoticePolicy(70, 300);

	@ParameterizedTest(quoteTextArguments = false, name = "{0} mg/dL은 LOW_GLUCOSE")
	@ValueSource(ints = { 20, 69 })
	void low(int value) {
		assertThat(policy.noticeFor(value)).contains(SafetyNotice.LOW_GLUCOSE);
	}

	@ParameterizedTest(quoteTextArguments = false, name = "{0} mg/dL은 안내 없음")
	@ValueSource(ints = { 70, 120, 299 })
	void none(int value) {
		assertThat(policy.noticeFor(value)).isEmpty();
	}

	@ParameterizedTest(quoteTextArguments = false, name = "{0} mg/dL은 VERY_HIGH_GLUCOSE")
	@ValueSource(ints = { 300, 600 })
	void veryHigh(int value) {
		assertThat(policy.noticeFor(value)).contains(SafetyNotice.VERY_HIGH_GLUCOSE);
	}

}
