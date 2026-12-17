package com.glucomate.record.domain.exercise;

import java.time.Instant;

/**
 * 운동 기록 요청 값. recordedAt은 비어 있을 수 있다.
 */
public record ExerciseInput(ExerciseKind kind, Instant startedAt, int durationMin, ExerciseIntensity intensity,
		Instant recordedAt) {

}
