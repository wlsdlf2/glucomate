package com.glucomate.record.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

@DisplayName("동시 요청 재시도 대상 판정")
class IdempotencyConflictTest {

	static final String KEY_CONSTRAINT = "uq_glucose_records_client_request";

	@Test
	@DisplayName("멱등 키 유니크 제약 위반이면 다시 시도한다")
	void idempotencyKeyConstraint() {
		assertThat(IdempotencyConflict.isKeyConflict(violation(KEY_CONSTRAINT), KEY_CONSTRAINT)).isTrue();
	}

	@Test
	@DisplayName("다른 제약(CHECK · FK) 위반이면 다시 시도하지 않는다")
	void otherConstraint() {
		assertThat(IdempotencyConflict.isKeyConflict(violation("glucose_records_value_mg_dl_check"), KEY_CONSTRAINT))
				.isFalse();
	}

	@Test
	@DisplayName("제약 이름을 알 수 없으면 다시 시도하지 않는다")
	void unknownCause() {
		assertThat(IdempotencyConflict.isKeyConflict(new DataIntegrityViolationException("x"), KEY_CONSTRAINT))
				.isFalse();
	}

	private static DataIntegrityViolationException violation(String constraint) {
		return new DataIntegrityViolationException("x",
				new ConstraintViolationException("x", new SQLException("x"), constraint));
	}

}
