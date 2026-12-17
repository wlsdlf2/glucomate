package com.glucomate.record.domain.glucose;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 혈당 기록 입력 규칙. Spring · DB에 의존하지 않는다.
 */
public class GlucoseRecordPolicy {

	private final RecordLimits limits;

	public GlucoseRecordPolicy(RecordLimits limits) {
		this.limits = limits;
	}

	/**
	 * 규칙에 맞지 않는 항목. 비어 있으면 저장할 수 있다.
	 */
	public List<Violation> violations(GlucoseInput input, Instant now) {
		var violations = new ArrayList<Violation>();
		if (input.valueMgDl() < limits.glucoseMin() || input.valueMgDl() > limits.glucoseMax()) {
			violations.add(new Violation("valueMgDl", GlucoseRule.VALUE_OUT_OF_RANGE));
		}
		var latest = now.plus(limits.futureTolerance());
		if (input.measuredAt().isAfter(latest)) {
			violations.add(new Violation("measuredAt", GlucoseRule.IN_FUTURE));
		}
		if (input.recordedAt() != null && input.recordedAt().isAfter(latest)) {
			violations.add(new Violation("recordedAt", GlucoseRule.IN_FUTURE));
		}
		// 이모지처럼 두 char인 글자도 1자로 센다 (PostgreSQL varchar 길이와 같음)
		if (input.memo() != null && input.memo().codePointCount(0, input.memo().length()) > limits.memoMaxLength()) {
			violations.add(new Violation("memo", GlucoseRule.MEMO_TOO_LONG));
		}
		return List.copyOf(violations);
	}

}
