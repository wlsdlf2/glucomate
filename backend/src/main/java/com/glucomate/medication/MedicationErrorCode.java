package com.glucomate.medication;

import org.springframework.http.HttpStatus;

import com.glucomate.common.error.ErrorCode;

/** 복약 에러 코드. 메시지에 약 이름을 넣지 않는다 */
public enum MedicationErrorCode implements ErrorCode {

	MEDICATION_DATE_NOT_EDITABLE(HttpStatus.BAD_REQUEST, "오늘의 복약만 체크할 수 있어요."),
	MEDICATION_NOT_DUE(HttpStatus.BAD_REQUEST, "그날 챙기는 시점이 아니에요."),
	MEDICATION_SLOT_DUPLICATED(HttpStatus.CONFLICT, "같은 시점의 복약 일정이 이미 있어요."),
	MEDICATION_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "복약 일정을 더 만들 수 없어요.");

	private final HttpStatus status;

	private final String message;

	MedicationErrorCode(HttpStatus status, String message) {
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
