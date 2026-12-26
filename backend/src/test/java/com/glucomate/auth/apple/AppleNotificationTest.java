package com.glucomate.auth.apple;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Apple 서버 알림")
class AppleNotificationTest {

	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource({ "consent-revoked, true", "account-deleted, true", "account-delete, true", "email-enabled, false",
			"email-disabled, false" })
	@DisplayName("연결 해제 · 계정 삭제 알림만 로그아웃시킨다")
	void endsAuthorization(String type, boolean expected) {
		assertThat(new AppleNotification(type, "apple-user").endsAuthorization()).isEqualTo(expected);
	}

	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource({ "account-deleted, true", "account-delete, true", "consent-revoked, false", "email-disabled, false" })
	@DisplayName("Apple 계정 삭제 알림만 데이터를 지운다")
	void deletesAccount(String type, boolean expected) {
		assertThat(new AppleNotification(type, "apple-user").deletesAccount()).isEqualTo(expected);
	}

}
