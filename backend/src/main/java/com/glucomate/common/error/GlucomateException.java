package com.glucomate.common.error;

/**
 * 에러 코드로 응답할 예외. 메시지는 에러 코드뿐이라 혈당 수치 · 약 이름 · 메모가 들어갈 수 없다.
 */
public class GlucomateException extends RuntimeException {

	private final ErrorCode errorCode;

	public GlucomateException(ErrorCode errorCode) {
		super(errorCode.code());
		this.errorCode = errorCode;
	}

	public ErrorCode errorCode() {
		return errorCode;
	}
}
