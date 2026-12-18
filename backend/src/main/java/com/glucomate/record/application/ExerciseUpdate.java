package com.glucomate.record.application;

import java.time.Instant;

import com.glucomate.record.domain.exercise.ExerciseIntensity;
import com.glucomate.record.domain.exercise.ExerciseKind;

/**
 * 운동 기록 수정 요청: 수정 가능한 항목 전체와 앱이 읽어 온 version.
 */
public record ExerciseUpdate(long version, ExerciseKind kind, Instant startedAt, int durationMin,
		ExerciseIntensity intensity) {

}
