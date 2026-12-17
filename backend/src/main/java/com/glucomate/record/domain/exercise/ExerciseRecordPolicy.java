package com.glucomate.record.domain.exercise;

import java.time.Instant;
import java.util.List;

/**
 * 운동 기록 입력 규칙. Spring · DB에 의존하지 않는다.
 */
public class ExerciseRecordPolicy {

	private final ExerciseLimits limits;

	public ExerciseRecordPolicy(ExerciseLimits limits) {
		this.limits = limits;
	}

	/**
	 * 규칙에 맞지 않는 항목. 비어 있으면 저장할 수 있다.
	 */
	public List<ExerciseViolation> violations(ExerciseInput input, Instant now) {
		return List.of();
	}

}
