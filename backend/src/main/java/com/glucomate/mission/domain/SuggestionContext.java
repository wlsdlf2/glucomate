package com.glucomate.mission.domain;

import java.util.List;
import java.util.Map;

import com.glucomate.user.MeasureFrequency;

/**
 * 제안에 필요한 값.
 *
 * @param inProgress 진행 중인 실험의 대상
 * @param suggestedToday 오늘(사용자 현지) 이미 만든 제안의 대상 (거절 · 수락한 것도)
 * @param timeSlots I-05 시간대 키 → 시간 범위
 */
public record SuggestionContext(List<InsightCandidate> insights, MeasureFrequency frequency,
		List<MissionTarget> inProgress, List<MissionTarget> suggestedToday, Map<String, HourRange> timeSlots) {
}
