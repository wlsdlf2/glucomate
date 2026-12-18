package com.glucomate.record.domain.fasting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 기간의 일별 공복 값 요약. 값이 없으면 둘 다 null (0이 아님).
 *
 * @param averageMgDl 평균, mg/dL 정수 반올림
 * @param inRangePercent 목표 범위 안 비율, 0~100 정수 반올림
 */
public record FastingSummary(Integer averageMgDl, Integer inRangePercent) {

	public static FastingSummary of(List<Integer> dailyValues, FastingTarget target) {
		if (dailyValues.isEmpty()) {
			return new FastingSummary(null, null);
		}
		long sum = dailyValues.stream().mapToLong(Integer::longValue).sum();
		long inRange = dailyValues.stream().filter(target::contains).count();
		return new FastingSummary(roundedRatio(sum, dailyValues.size()),
				roundedRatio(inRange * 100, dailyValues.size()));
	}

	// 부동소수점 오차 없이 반올림 (0.5 → 1)
	private static int roundedRatio(long numerator, int denominator) {
		return BigDecimal.valueOf(numerator)
			.divide(BigDecimal.valueOf(denominator), 0, RoundingMode.HALF_UP)
			.intValueExact();
	}

}
