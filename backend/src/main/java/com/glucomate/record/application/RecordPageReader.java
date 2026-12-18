package com.glucomate.record.application;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.record.domain.query.RecordCursor;
import com.glucomate.record.domain.query.RecordPage;
import com.glucomate.record.domain.query.RecordQueryPolicy;

/**
 * 기록 목록 한 페이지 읽기 (혈당 · 식사 · 운동 공통): 조회 조건 검사 → size + 1건 읽기 → 다음 커서.
 */
@Component
class RecordPageReader {

	/** 커서가 없으면 첫 페이지, 있으면 그 위치 다음부터 limit건 */
	interface Fetch<E> {

		List<E> fetch(RecordCursor after, Limit limit);

	}

	private final RecordQueryPolicy policy;

	RecordPageReader(RecordQueryPolicy policy) {
		this.policy = policy;
	}

	<E> RecordPage<E> read(RecordQuery query, Fetch<E> fetch, Function<E, RecordCursor> cursorOf) {
		var violations = policy.violations(query.from(), query.to(), query.size(), query.cursor());
		if (!violations.isEmpty()) {
			// 조회 조건은 API 명세에 전용 코드가 없어 항목 코드도 VALIDATION_FAILED
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
				.map(v -> new FieldViolation(v.field(), CommonErrorCode.VALIDATION_FAILED))
				.toList());
		}
		int size = policy.sizeOf(query.size());
		var after = query.cursor() == null ? null : RecordCursor.decode(query.cursor()).orElseThrow();
		return RecordPage.of(fetch.fetch(after, Limit.of(size + 1)), size, cursorOf);
	}

}
