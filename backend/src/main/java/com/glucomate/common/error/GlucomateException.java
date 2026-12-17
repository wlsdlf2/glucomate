package com.glucomate.common.error;

import java.util.List;

/**
 * 에러 코드로 응답할 예외. 메시지는 에러 코드뿐이라 혈당 수치 · 약 이름 · 메모가 들어갈 수 없다.
 */
public class GlucomateException extends RuntimeException {

	private final ErrorCode errorCode;

	private final List<FieldViolation> violations;

	public GlucomateException(ErrorCode errorCode) {
		this(errorCode, List.of());
	}

	/**
	 * 항목별 에러를 함께 내려준다 (응답의 errors). 항목 이름과 코드만 담고 요청 값은 담지 않는다.
	 */
	public GlucomateException(ErrorCode errorCode, List<FieldViolation> violations) {
		super(errorCode.code());
		this.errorCode = errorCode;
		this.violations = List.copyOf(violations);
	}

	public ErrorCode errorCode() {
		return errorCode;
	}

	public List<FieldViolation> violations() {
		return violations;
	}

	public record FieldViolation(String field, ErrorCode code) {
	}
}
