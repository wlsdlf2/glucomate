package com.glucomate.record.application;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * 동시 요청 재시도 대상 판정: 멱등 키 유니크 제약 위반일 때만 새 트랜잭션으로 다시 판단한다.
 * CHECK · FK 같은 다른 제약 위반은 다시 시도해도 같으므로 그대로 넘긴다.
 */
final class IdempotencyConflict {

	private IdempotencyConflict() {
	}

	static boolean isKeyConflict(DataIntegrityViolationException ex, String constraintName) {
		return ex.getCause() instanceof ConstraintViolationException violation
				&& constraintName.equalsIgnoreCase(violation.getConstraintName());
	}

}
