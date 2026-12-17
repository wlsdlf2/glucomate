package com.glucomate.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Refresh 토큰 회전 규칙")
class RefreshTokenPolicyTest {

	static final Instant ISSUED_AT = Instant.parse("2026-12-16T00:00:00Z");

	// 설정값 표 7절 auth.refresh-token-ttl: 14일 (회전)
	final RefreshTokenPolicy policy = new RefreshTokenPolicy(Duration.ofDays(14));

	@Test
	@DisplayName("발급 시각에서 14일 뒤가 만료 시각이다")
	void expiresFourteenDaysAfterIssue() {
		assertThat(policy.expiresAt(ISSUED_AT)).isEqualTo(ISSUED_AT.plus(Duration.ofDays(14)));
	}

	@Nested
	@DisplayName("만료")
	class Expiry {

		@Test
		@DisplayName("발급 13일 23시간 59분 후에는 회전한다")
		void rotatesJustBeforeExpiry() {
			var now = ISSUED_AT.plus(Duration.ofDays(14).minusMinutes(1));

			assertThat(policy.decide(fresh(), now)).isEqualTo(RefreshDecision.ROTATE);
		}

		@Test
		@DisplayName("발급 14일 후에는 만료로 거부한다")
		void rejectsAtExpiry() {
			var now = ISSUED_AT.plus(Duration.ofDays(14));

			assertThat(policy.decide(fresh(), now)).isEqualTo(RefreshDecision.INVALID);
		}
	}

	@Nested
	@DisplayName("회전과 재사용")
	class Rotation {

		@Test
		@DisplayName("처음 쓰는 유효한 Refresh는 회전한다")
		void rotatesUnusedToken() {
			assertThat(policy.decide(fresh(), ISSUED_AT.plus(Duration.ofHours(1))))
					.isEqualTo(RefreshDecision.ROTATE);
		}

		@Test
		@DisplayName("이미 회전에 쓴 Refresh를 다시 쓰면 재사용으로 판정한다")
		void detectsReuse() {
			var used = withUsedAt(ISSUED_AT.plus(Duration.ofHours(1)));

			assertThat(policy.decide(used, ISSUED_AT.plus(Duration.ofHours(2))))
					.isEqualTo(RefreshDecision.REUSED);
		}

		// 사용된 토큰이 다시 들어온 것 자체가 탈취 신호라서, 만료됐어도 재사용으로 본다
		@Test
		@DisplayName("이미 쓴 Refresh는 만료된 뒤에 다시 써도 재사용으로 판정한다")
		void detectsReuseEvenAfterExpiry() {
			var used = withUsedAt(ISSUED_AT.plus(Duration.ofHours(1)));

			assertThat(policy.decide(used, ISSUED_AT.plus(Duration.ofDays(20))))
					.isEqualTo(RefreshDecision.REUSED);
		}
	}

	@Nested
	@DisplayName("폐기")
	class Revocation {

		@Test
		@DisplayName("로그아웃으로 폐기된 Refresh는 거부한다")
		void rejectsRevokedToken() {
			var revoked = new RefreshTokenState(ISSUED_AT, expiry(), null, ISSUED_AT.plus(Duration.ofHours(1)));

			assertThat(policy.decide(revoked, ISSUED_AT.plus(Duration.ofHours(2))))
					.isEqualTo(RefreshDecision.INVALID);
		}

		// 재사용 감지로 전부 폐기된 뒤에 같은 토큰이 또 오면, 이미 조치했으니 다시 폐기하지 않고 거부만 한다
		@Test
		@DisplayName("사용됐고 폐기된 Refresh는 재사용이 아니라 거부로 판정한다")
		void revokedTakesPrecedenceOverUsed() {
			var usedAndRevoked = new RefreshTokenState(ISSUED_AT, expiry(),
					ISSUED_AT.plus(Duration.ofHours(1)), ISSUED_AT.plus(Duration.ofHours(2)));

			assertThat(policy.decide(usedAndRevoked, ISSUED_AT.plus(Duration.ofHours(3))))
					.isEqualTo(RefreshDecision.INVALID);
		}
	}

	static Instant expiry() {
		return ISSUED_AT.plus(Duration.ofDays(14));
	}

	static RefreshTokenState fresh() {
		return new RefreshTokenState(ISSUED_AT, expiry(), null, null);
	}

	static RefreshTokenState withUsedAt(Instant usedAt) {
		return new RefreshTokenState(ISSUED_AT, expiry(), usedAt, null);
	}
}
