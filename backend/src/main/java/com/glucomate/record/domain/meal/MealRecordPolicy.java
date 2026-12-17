package com.glucomate.record.domain.meal;

import java.time.Instant;
import java.util.List;

/**
 * 식사 기록 입력 규칙. Spring · DB에 의존하지 않는다.
 */
public class MealRecordPolicy {

	private final MealLimits limits;

	public MealRecordPolicy(MealLimits limits) {
		this.limits = limits;
	}

	/**
	 * 규칙에 맞지 않는 항목. 비어 있으면 저장할 수 있다.
	 */
	public List<MealViolation> violations(MealInput input, Instant now) {
		return List.of();
	}

}
