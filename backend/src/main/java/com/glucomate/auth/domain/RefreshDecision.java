package com.glucomate.auth.domain;

/**
 * Refresh 토큰으로 갱신을 요청했을 때의 판정.
 */
public enum RefreshDecision {

	/** 새 Access · Refresh를 발급하고 이 토큰은 사용됨으로 표시 */
	ROTATE,

	/** 이미 회전된 토큰을 다시 씀 (탈취 의심) → 그 사용자의 Refresh 전부 폐기, 401 REFRESH_TOKEN_REUSED */
	REUSED,

	/** 만료 · 폐기된 토큰 → 401 REFRESH_TOKEN_INVALID */
	INVALID
}
