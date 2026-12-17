package com.glucomate.record.domain.exercise;

import java.time.Instant;
import java.util.ArrayList;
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
		var violations = new ArrayList<ExerciseViolation>();
		// 운동 중에 기록할 수 있도록 끝나는 시각(시작 + 운동 시간)이 아니라 시작 시각만 본다
		var latest = now.plus(limits.futureTolerance());
		if (input.startedAt().isAfter(latest)) {
			violations.add(new ExerciseViolation("startedAt", ExerciseRule.IN_FUTURE));
		}
		if (input.recordedAt() != null && input.recordedAt().isAfter(latest)) {
			violations.add(new ExerciseViolation("recordedAt", ExerciseRule.IN_FUTURE));
		}
		if (input.durationMin() < limits.durationMin() || input.durationMin() > limits.durationMax()) {
			violations.add(new ExerciseViolation("durationMin", ExerciseRule.DURATION_OUT_OF_RANGE));
		}
		return List.copyOf(violations);
	}

}
