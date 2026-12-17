package com.glucomate.auth.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * Refresh 토큰 회전 규칙. Spring · DB에 의존하지 않고, 현재 시각은 인자로 받는다.
 */
public class RefreshTokenPolicy {

	private final Duration ttl;

	/**
	 * @param ttl Refresh 유효 기간 (설정값 표 auth.refresh-token-ttl)
	 */
	public RefreshTokenPolicy(Duration ttl) {
		this.ttl = ttl;
	}

	public Instant expiresAt(Instant issuedAt) {
		return issuedAt.plus(ttl);
	}

	/**
	 * 판정 순서: 폐기됨 → 거부, 이미 사용됨 → 재사용(만료 여부와 관계없이), 만료 시각부터 → 거부, 그 밖 → 회전.
	 */
	public RefreshDecision decide(RefreshTokenState token, Instant now) {
		if (token.revokedAt() != null) {
			return RefreshDecision.INVALID;
		}
		if (token.usedAt() != null) {
			return RefreshDecision.REUSED;
		}
		if (!now.isBefore(token.expiresAt())) {
			return RefreshDecision.INVALID;
		}
		return RefreshDecision.ROTATE;
	}
}
