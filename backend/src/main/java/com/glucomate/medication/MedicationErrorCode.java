package com.glucomate.medication;

import org.springframework.http.HttpStatus;

import com.glucomate.common.error.ErrorCode;

/** 복약 에러 코드. 메시지에 약 이름을 넣지 않는다 */
public enum MedicationErrorCode implements ErrorCode {

	MEDICATION_DATE_NOT_EDITABLE(HttpStatus.BAD_REQUEST, "오늘의 복약만 체크할 수 있어요."),
	MEDICATION_NOT_DUE(HttpStatus.BAD_REQUEST, "그날 챙기는 시점이 아니에요."),
	MEDICATION_SLOT_DUPLICATED(HttpStatus.CONFLICT, "같은 시점의 복약 일정이 이미 있어요."),
	MEDICATION_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "복약 일정을 더 만들 수 없어요."),
	/** 항목별 코드 (응답 errors[].code, 전체 code는 VALIDATION_FAILED) */
	MEDICATION_TIME_REQUIRED(HttpStatus.BAD_REQUEST, "시각을 골라 주세요."),
	MEDICATION_TIME_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "직접 시각일 때만 시각을 정할 수 있어요."),
	MEDICATION_DAYS_REQUIRED(HttpStatus.BAD_REQUEST, "요일을 하나 이상 골라 주세요."),
	MEDICATION_DAYS_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "매일 챙기는 약은 요일을 고르지 않아요."),
	MEDICATION_DAYS_ONE_DAY(HttpStatus.BAD_REQUEST, "주 1회는 요일을 하나만 골라 주세요."),
	MEDICATION_LABELS_TOO_MANY(HttpStatus.BAD_REQUEST, "별칭이 너무 많아요."),
	MEDICATION_LABEL_LENGTH(HttpStatus.BAD_REQUEST, "별칭 길이를 확인해 주세요.");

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
