package com.glucomate.record.application;

import java.time.Instant;

import com.glucomate.record.domain.exercise.ExerciseIntensity;
import com.glucomate.record.domain.exercise.ExerciseKind;

/**
 * 운동 기록 응답.
 */
public record ExerciseRecordView(long id, ExerciseKind kind, Instant startedAt, int durationMin,
		ExerciseIntensity intensity) {

}
