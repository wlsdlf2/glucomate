package com.glucomate.record.domain.glucose;

import java.time.Instant;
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
		return List.of();
	}

}
