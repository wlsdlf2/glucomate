package com.glucomate.mission.domain;

import java.util.List;

/**
 * 실험 기간의 수행.
 *
 * @param days 수행한 날, 날짜 순
 * @param mealIds 수행한 식사 (식사로 판정하는 실험), 식사 시각 순
 */
public record MissionProgress(List<PerformedDay> days, List<Long> mealIds) {
}
