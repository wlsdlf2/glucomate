package com.glucomate.record.domain.query;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 기록 목록 조회 조건 규칙 (기간 from 포함 · to 제외, 커서 페이지네이션). Spring · DB에 의존하지 않는다.
 */
public class RecordQueryPolicy {

	private final PageLimits limits;

	public RecordQueryPolicy(PageLimits limits) {
		this.limits = limits;
	}

	/** 규칙에 맞지 않는 항목. 비어 있으면 조회할 수 있다. size · cursor는 비어 있을 수 있다 */
	public List<QueryViolation> violations(Instant from, Instant to, Integer size, String cursor) {
		var violations = new ArrayList<QueryViolation>();
		if (!to.isAfter(from)) {
			violations.add(new QueryViolation("to", QueryRule.PERIOD_INVALID));
		}
		if (size != null && (size < 1 || size > limits.maxSize())) {
			violations.add(new QueryViolation("size", QueryRule.SIZE_OUT_OF_RANGE));
		}
		if (cursor != null && RecordCursor.decode(cursor).isEmpty()) {
			violations.add(new QueryViolation("cursor", QueryRule.CURSOR_INVALID));
		}
		return List.copyOf(violations);
	}

	/** 보낸 size, 없으면 기본값 */
	public int sizeOf(Integer size) {
		return size != null ? size : limits.defaultSize();
	}

}
