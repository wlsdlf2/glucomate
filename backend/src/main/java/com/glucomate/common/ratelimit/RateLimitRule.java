package com.glucomate.common.ratelimit;

/** 함께 세는 요청 묶음. 한도는 glucomate.rate-limit.rules */
public enum RateLimitRule {

	/** 로그인 (IP별) */
	LOGIN,
	/** 토큰 갱신 (IP별) */
	TOKEN_REFRESH,
	/** 기록 생성 · 복약 체크 (사용자별) */
	RECORD_WRITE

}
