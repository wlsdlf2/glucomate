package com.glucomate.record.application;

import java.util.List;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.record.domain.query.QueryViolation;

/**
 * 조회 조건 위반(기록 목록 · 일별 공복)을 400 응답으로. 조회 조건은 API 명세에 전용 코드가 없어 항목 코드도
 * VALIDATION_FAILED.
 */
final class QueryViolations {

	private QueryViolations() {
	}

	static void throwIfAny(List<QueryViolation> violations) {
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
				.map(v -> new FieldViolation(v.field(), CommonErrorCode.VALIDATION_FAILED))
				.toList());
		}
	}

}
