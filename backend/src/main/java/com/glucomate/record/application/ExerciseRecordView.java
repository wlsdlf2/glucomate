package com.glucomate.record.application;

import java.time.Instant;

import com.glucomate.record.domain.exercise.ExerciseIntensity;
import com.glucomate.record.domain.exercise.ExerciseKind;

/**
 * 운동 기록 응답. version은 수정 요청에 그대로 보낸다.
 */
public record ExerciseRecordView(long id, ExerciseKind kind, Instant startedAt, int durationMin,
		ExerciseIntensity intensity, long version) {

}
