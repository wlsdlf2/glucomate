package com.glucomate.mission.domain;

/**
 * 새로 만들 제안 하나.
 *
 * @param insightId 근거 인사이트, 기록 습관 실험은 null
 * @param reason 고른 이유 (인사이트 한 줄 요약 또는 기록 안내)
 */
public record MissionPlan(MissionTarget target, Long insightId, int targetCount, String reason) {
}
