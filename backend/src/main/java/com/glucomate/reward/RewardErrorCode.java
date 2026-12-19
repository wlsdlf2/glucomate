package com.glucomate.reward;

import org.springframework.http.HttpStatus;

import com.glucomate.common.error.ErrorCode;

/** 별사탕 · 방 에러 코드 (API 명세 '에러 코드' 목록) */
public enum RewardErrorCode implements ErrorCode {

	INSUFFICIENT_BALANCE(HttpStatus.CONFLICT, "별사탕이 모자라요."),
	ITEM_ALREADY_OWNED(HttpStatus.CONFLICT, "이미 가진 아이템이에요."),
	ITEM_NOT_AVAILABLE(HttpStatus.NOT_FOUND, "지금 살 수 없는 아이템이에요."),
	ITEM_NOT_OWNED(HttpStatus.CONFLICT, "갖고 있지 않은 아이템이에요."),
	IDEMPOTENCY_KEY_CONFLICT(HttpStatus.CONFLICT, "같은 요청 ID로 다른 내용이 이미 저장되어 있어요.");

	private final HttpStatus status;

	private final String message;

	RewardErrorCode(HttpStatus status, String message) {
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
