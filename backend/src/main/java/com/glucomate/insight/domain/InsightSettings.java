package com.glucomate.insight.domain;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * 계산 기준 (설정값 표 2절 + docs/decisions.md 2026-12-19). 값은 glucomate.insight.* 설정 키에서 온다.
 *
 * @param windowDays 오늘부터 며칠 전까지 (30이면 30일 전 포함 · 31일 전 제외)
 * @param slotStartHours I-05 시간대 시작 시각 (새벽 · 오전 · 오후 · 저녁 순, 첫 값은 0)
 * @param dinnerCutoffHour I-07 저녁 시각 기준 (이 시각 전 · 이후)
 */
public record InsightSettings(int windowDays, int minCarbBucket, int minMealType, int minExerciseGroup, int minMenu,
		int minOutOfRange, int minFastingPeriod, int minDinnerFasting, int carbLowMaxG, int carbMediumMaxG,
		List<Integer> slotStartHours, int dinnerCutoffHour) {

	/** 설정값 표의 기본값 */
	public static InsightSettings defaults() {
		return new InsightSettings(30, 5, 5, 4, 3, 20, 4, 4, 45, 75, List.of(0, 6, 12, 18), 20);
	}

	public InsightSettings {
		if (slotStartHours.size() != 4 || slotStartHours.getFirst() != 0) {
			throw new IllegalArgumentException("slotStartHours는 0으로 시작하는 4개");
		}
		slotStartHours = List.copyOf(slotStartHours);
	}

	/** 오늘(사용자 타임존)을 기준으로 한 계산 기간 */
	public InsightWindow windowFor(LocalDate today, ZoneId zone) {
		var first = today.minusDays(windowDays);
		return new InsightWindow(first, today, first.atStartOfDay(zone).toInstant(),
				today.plusDays(1).atStartOfDay(zone).toInstant());
	}

	/** 탄수 구간: 정도가 있으면 그대로, 그램만 있으면 기준으로 나눔 (45g 미만 적게 · 75g 미만 보통 · 그 이상 많이) */
	public Optional<CarbsLevel> carbBucketOf(CarbsLevel level, Integer grams) {
		if (level != null) {
			return Optional.of(level);
		}
		if (grams == null) {
			return Optional.empty();
		}
		if (grams < carbLowMaxG) {
			return Optional.of(CarbsLevel.LOW);
		}
		return Optional.of(grams < carbMediumMaxG ? CarbsLevel.MEDIUM : CarbsLevel.HIGH);
	}

}
