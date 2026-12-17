package com.glucomate.record.domain.exercise;

/**
 * 운동 기록 규칙에 맞지 않는 항목과 위반 종류.
 */
public record ExerciseViolation(String field, ExerciseRule rule) {

}
