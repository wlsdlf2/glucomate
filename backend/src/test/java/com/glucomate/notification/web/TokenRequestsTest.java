package com.glucomate.notification.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TokenRequestsTest {

	@Test
	@DisplayName("토큰 요청의 문자열 표현에 토큰이 없다 (로그 · 예외 메시지에 남지 않게)")
	void noTokenInToString() {
		assertThat(new NotificationController.TokenRequest("ANDROID", "secret-token").toString())
			.doesNotContain("secret-token");
		assertThat(new NotificationController.DeleteTokenRequest("secret-token").toString()).doesNotContain("secret-token");
	}

}
