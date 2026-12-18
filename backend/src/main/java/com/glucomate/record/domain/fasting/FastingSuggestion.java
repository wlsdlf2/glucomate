package com.glucomate.record.domain.fasting;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/**
 * 공복 자동 제안: 그날(사용자 타임존) 첫 혈당 기록이고 마지막 식사 후 기준 시간 이상 지났으면 측정 구분 기본값을
 * '공복'으로 제안한다. 측정 시각보다 늦은 식사는 보지 않고, 측정 전 식사가 없으면 제안하지 않는다.
 * Spring · DB에 의존하지 않는다.
 */
public class FastingSuggestion {

	private final FastingPolicy policy;

	public FastingSuggestion(FastingPolicy policy) {
		this.policy = policy;
	}

	/**
	 * @param measuredAt 기록하려는 측정 시각
	 * @param zone 사용자 타임존 (하루 경계)
	 * @param readingTimes 이미 있는 혈당 기록의 측정 시각
	 * @param mealTimes 식사 시각
	 */
	public boolean suggests(Instant measuredAt, ZoneId zone, List<Instant> readingTimes, List<Instant> mealTimes) {
		return isFirstOfDay(measuredAt, zone, readingTimes) && longEnoughSinceLastMeal(measuredAt, mealTimes);
	}

	private boolean isFirstOfDay(Instant measuredAt, ZoneId zone, List<Instant> readingTimes) {
		var startOfDay = measuredAt.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant();
		return readingTimes.stream().noneMatch(at -> !at.isBefore(startOfDay) && at.isBefore(measuredAt));
	}

	private boolean longEnoughSinceLastMeal(Instant measuredAt, List<Instant> mealTimes) {
		return mealTimes.stream()
			.filter(eatenAt -> !eatenAt.isAfter(measuredAt))
			.max(Comparator.naturalOrder())
			.map(lastMeal -> Duration.between(lastMeal, measuredAt).compareTo(policy.minSinceMeal()) >= 0)
			.orElse(false);
	}

}
