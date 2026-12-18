package com.glucomate.insight.domain;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** 한 사용자의 계산 기간 안 기록. today는 사용자 타임존의 오늘 */
public record InsightData(List<MealSample> meals, List<GlucoseSample> readings, List<FastingSample> fastingDays,
		TargetRanges targets, ZoneId zone, LocalDate today) {
}
