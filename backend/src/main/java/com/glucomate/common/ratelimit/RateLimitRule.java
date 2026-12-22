package com.glucomate.common.ratelimit;

/** 함께 세는 요청 묶음. 한도는 glucomate.rate-limit.rules */
public enum RateLimitRule {

	/** 로그인 (IP별) */
	LOGIN(Basis.ADDRESS),
	/** 토큰 갱신 (IP별) */
	TOKEN_REFRESH(Basis.ADDRESS),
	/** 기록 생성 · 복약 체크 (사용자별) */
	RECORD_WRITE(Basis.USER);

	enum Basis {

		ADDRESS, USER

	}

	private final Basis basis;

	RateLimitRule(Basis basis) {
		this.basis = basis;
	}

	Basis basis() {
		return basis;
	}

}
