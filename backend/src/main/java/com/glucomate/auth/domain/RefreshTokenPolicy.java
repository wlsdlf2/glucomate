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
		return null;
	}

	public RefreshDecision decide(RefreshTokenState token, Instant now) {
		return null;
	}
}
