package com.glucomate.auth;

import org.springframework.http.HttpStatus;

import com.glucomate.common.error.ErrorCode;

/**
 * 인증 영역 에러 코드 (API 명세 '에러 코드' 목록). AUTH_TOKEN_EXPIRED는 토큰 검증이 있는 공통 코드에 둔다.
 */
public enum AuthErrorCode implements ErrorCode {

	SOCIAL_LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "소셜 로그인에 실패했어요. 다시 시도해 주세요."),
	REFRESH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."),
	REFRESH_TOKEN_REUSED(HttpStatus.UNAUTHORIZED, "보안을 위해 다시 로그인해 주세요.");

	private final HttpStatus status;

	private final String message;

	AuthErrorCode(HttpStatus status, String message) {
		this.status = status;
		this.message = message;
	}

	@Override
	public HttpStatus status() {
		return status;
	}

	@Override
	public String message() {
		return message;
	}

}
