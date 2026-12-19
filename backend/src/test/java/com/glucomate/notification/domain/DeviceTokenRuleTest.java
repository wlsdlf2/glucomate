package com.glucomate.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DeviceTokenRuleTest {

	@ParameterizedTest(name = "길이 {0} → {1}")
	@CsvSource({ "0, false", "1, true", "4096, true", "4097, false" })
	@DisplayName("토큰은 1자 이상 4096자까지")
	void length(int length, boolean ok) {
		assertThat(DeviceTokenRule.valid("a".repeat(length))).isEqualTo(ok);
	}

	@ParameterizedTest(name = "\"{0}\" → {1}")
	@CsvSource({ "'abc:DEF_12-x.y', true", "'has space', false", "'tab\there', false", "'줄바꿈', false" })
	@DisplayName("영문 · 숫자 · : _ - . 만 (공백 · 한글 없음)")
	void characters(String token, boolean ok) {
		assertThat(DeviceTokenRule.valid(token)).isEqualTo(ok);
	}

}
