package com.glucomate.auth.domain;

import java.time.Instant;

/**
 * 판정에 필요한 Refresh 토큰의 상태.
 *
 * @param usedAt 회전에 쓰인 시각. 안 쓰였으면 null
 * @param revokedAt 로그아웃 · 재사용 감지로 폐기된 시각. 폐기 안 됐으면 null
 */
public record RefreshTokenState(Instant issuedAt, Instant expiresAt, Instant usedAt, Instant revokedAt) {
}
