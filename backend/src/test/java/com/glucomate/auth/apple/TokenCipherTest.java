package com.glucomate.auth.apple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Apple 토큰 암호화")
class TokenCipherTest {

	private final TokenCipher cipher = new TokenCipher(key((byte) 1));

	@Test
	@DisplayName("암호화한 값에는 원문이 없고, 같은 키로 되돌릴 수 있다")
	void roundTrip() {
		var encrypted = cipher.encrypt("refresh-token");

		assertThat(encrypted).doesNotContain("refresh-token");
		assertThat(cipher.decrypt(encrypted)).isEqualTo("refresh-token");
		assertThat(cipher.encrypt("refresh-token")).isNotEqualTo(encrypted);
	}

	@Test
	@DisplayName("다른 키로는 되돌릴 수 없다")
	void wrongKey() {
		var encrypted = cipher.encrypt("refresh-token");

		assertThatThrownBy(() -> new TokenCipher(key((byte) 2)).decrypt(encrypted))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	@DisplayName("32바이트가 아닌 키는 시작할 때 거절한다")
	void shortKey() {
		assertThatThrownBy(() -> new TokenCipher(Base64.getEncoder().encodeToString(new byte[16])))
			.isInstanceOf(IllegalStateException.class);
	}

	static String key(byte fill) {
		var bytes = new byte[32];
		java.util.Arrays.fill(bytes, fill);
		return Base64.getEncoder().encodeToString(bytes);
	}

}
