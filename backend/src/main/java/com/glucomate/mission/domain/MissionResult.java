package com.glucomate.mission.domain;

/**
 * 실험 결과.
 *
 * @param baseline 평소 (기록 습관 실험은 null)
 * @param result 실험 때 (기록 습관 실험은 null)
 * @param performedDays 수행한 날 수
 * @param message 관찰 표현만 쓴 한 줄
 */
public record MissionResult(Verdict verdict, Stat baseline, Stat result, int performedDays, String message) {
}
