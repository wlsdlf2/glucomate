package com.glucomate.record.application;

import java.time.Instant;
import java.util.UUID;

import com.glucomate.record.domain.exercise.ExerciseIntensity;
import com.glucomate.record.domain.exercise.ExerciseKind;

/**
 * 운동 기록 요청. recordedAt(기기에 입력한 시각)이 비어 있으면 서버가 받은 시각을 쓴다.
 */
public record ExerciseCommand(UUID clientRequestId, ExerciseKind kind, Instant startedAt, int durationMin,
		ExerciseIntensity intensity, Instant recordedAt) {

}
