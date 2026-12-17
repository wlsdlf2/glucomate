package com.glucomate.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("JWT 비밀키")
class JwtSecretKeyTest {

	@ParameterizedTest(quoteTextArguments = false, name = "{0}바이트 비밀키는 거부한다")
	@ValueSource(ints = { 0, 31 })
	void rejectsShortSecret(int bytes) {
		assertThatThrownBy(() -> JwtSecretKey.from("k".repeat(bytes)))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@ParameterizedTest(quoteTextArguments = false, name = "{0}바이트 비밀키는 쓸 수 있다")
	@ValueSource(ints = { 32, 64 })
	void acceptsLongEnoughSecret(int bytes) {
		var key = JwtSecretKey.from("k".repeat(bytes));

		assertThat(key.getAlgorithm()).isEqualTo("HmacSHA256");
		assertThat(key.getEncoded()).hasSize(bytes);
	}

	@Test
	@DisplayName("거부할 때 예외 메시지에 비밀키 값을 넣지 않는다")
	void rejectionMessageHidesSecret() {
		var secret = "short-secret-value";

		assertThatThrownBy(() -> JwtSecretKey.from(secret))
				.isInstanceOf(IllegalArgumentException.class)
				.message().doesNotContain(secret);
	}

}
