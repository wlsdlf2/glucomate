package com.glucomate.common.error;

import org.springframework.http.HttpStatus;

/**
 * 모든 영역에 공통인 에러 코드 (API 명세 '에러 코드' 목록의 공통 영역).
 * METHOD_NOT_ALLOWED · UNSUPPORTED_MEDIA_TYPE은 목록에 없어 추가함 (docs/decisions.md).
 */
public enum CommonErrorCode implements ErrorCode {

	VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
	UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."),
	/** Access 토큰 검증이 common.security에 있어 공통 코드로 둔다 (API 명세에서는 '인증' 영역) */
	AUTH_TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "로그인 시간이 지났어요. 다시 시도해 주세요."),
	NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 정보를 찾을 수 없어요."),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식이에요."),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 요청 형식이에요."),
	RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많아요. 잠시 후 다시 시도해 주세요."),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 문제가 생겼어요. 잠시 후 다시 시도해 주세요.");

	private final HttpStatus status;
	private final String message;

	CommonErrorCode(HttpStatus status, String message) {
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
