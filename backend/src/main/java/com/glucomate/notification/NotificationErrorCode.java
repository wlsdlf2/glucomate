package com.glucomate.notification;

import org.springframework.http.HttpStatus;

import com.glucomate.common.error.ErrorCode;

public enum NotificationErrorCode implements ErrorCode {

	DEVICE_TOKEN_INVALID(HttpStatus.BAD_REQUEST, "푸시 토큰 형식이 올바르지 않아요.");

	private final HttpStatus status;

	private final String message;

	NotificationErrorCode(HttpStatus status, String message) {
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
