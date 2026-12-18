package com.glucomate.record;

import org.springframework.http.HttpStatus;

import com.glucomate.common.error.ErrorCode;

/**
 * 기록 영역 에러 코드 (API 명세 '에러 코드' 목록). 메시지에 수치 · 메모를 넣지 않는다.
 */
public enum RecordErrorCode implements ErrorCode {

	HEALTH_CONSENT_REVOKED(HttpStatus.FORBIDDEN, "건강정보 수집 동의를 철회해서 기록할 수 없어요."),
	GLUCOSE_VALUE_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "혈당 수치는 20~600 사이여야 합니다."),
	RECORDED_AT_IN_FUTURE(HttpStatus.BAD_REQUEST, "미래 시각으로는 기록할 수 없어요."),
	MEMO_TOO_LONG(HttpStatus.BAD_REQUEST, "메모가 너무 길어요."),
	IDEMPOTENCY_KEY_CONFLICT(HttpStatus.CONFLICT, "같은 요청 ID로 다른 내용이 이미 저장되어 있어요."),
	RECORD_VERSION_CONFLICT(HttpStatus.CONFLICT, "다른 기기에서 먼저 수정했어요. 최신 기록을 다시 불러와 주세요.");

	private final HttpStatus status;

	private final String message;

	RecordErrorCode(HttpStatus status, String message) {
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
