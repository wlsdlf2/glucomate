package com.glucomate.user;

import org.springframework.http.HttpStatus;

import com.glucomate.common.error.ErrorCode;

/**
 * 동의 영역 에러 코드 (API 명세 '에러 코드' 목록). HEALTH_CONSENT_REVOKED는 기록 API가 던지므로 record 모듈의 RecordErrorCode에 있다.
 */
public enum UserErrorCode implements ErrorCode {

	CONSENT_REQUIRED(HttpStatus.FORBIDDEN, "서비스를 이용하려면 필수 동의가 필요해요.");

	private final HttpStatus status;

	private final String message;

	UserErrorCode(HttpStatus status, String message) {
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
