package com.glucomate.record.domain.exercise;

import java.time.Duration;

/**
 * 운동 기록 입력의 허용 범위.
 *
 * @param durationMin 운동 시간 최솟값(분) (exercise.duration-min-minutes)
 * @param durationMax 운동 시간 최댓값(분) (exercise.duration-max-minutes)
 * @param futureTolerance 서버 시각보다 미래로 허용하는 기기 시계 오차 (record.future-tolerance)
 */
public record ExerciseLimits(int durationMin, int durationMax, Duration futureTolerance) {

}
