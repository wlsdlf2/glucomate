package com.glucomate.mission;

import org.springframework.http.HttpStatus;

import com.glucomate.common.error.ErrorCode;

/** 실험 에러 코드 (API 명세 '에러 코드' 목록) */
public enum MissionErrorCode implements ErrorCode {

	MISSION_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "동시에 할 수 있는 실험 수를 넘었어요."),
	MISSION_INVALID_STATE(HttpStatus.CONFLICT, "지금은 할 수 없는 실험이에요.");

	private final HttpStatus status;

	private final String message;

	MissionErrorCode(HttpStatus status, String message) {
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
