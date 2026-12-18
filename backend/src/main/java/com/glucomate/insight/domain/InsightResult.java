package com.glucomate.insight.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * 계산된 인사이트 하나. subjectKey는 같은 유형 안의 구분 (I-07은 DINNER_TIME · DINNER_CARBS), headline은 관찰 표현만 쓴
 * 한 줄 요약, sampleSize는 근거 표본 수.
 */
public record InsightResult(InsightType type, String subjectKey, String headline, int sampleSize,
		LocalDate periodStart, LocalDate periodEnd, List<InsightGroup> groups) {
}
